package dev.mh.seerahpori

import android.content.Context
import android.os.Looper
import java.util.WeakHashMap
import org.json.JSONArray
import org.json.JSONObject

data class Page(val link: String, val title: String, val note: String = "")

internal class BookmarkShelfWriteRefused : RuntimeException()

// Android's preference map may contain an unconfirmed candidate even after commit(false).
// Shared by StudyStore instances using the same process-cached preference object.
private class BookmarkLedger(initial:String?) {
    @Volatile var confirmed=initial
    var unresolved=false // only under the writer lock (this object)
}

class StudyStore(context: Context) {
    private val prefs = context.getSharedPreferences("shelf", Context.MODE_PRIVATE)
    // Separate namespace prevents unrelated playback/language writes from flushing a
    // failed bookmark candidate in the SharedPreferences in-memory map.
    private val bookmarkPrefs=context.getSharedPreferences("bookmarks-v1",Context.MODE_PRIVATE)
    companion object {
        private val bookmarkLedgers=WeakHashMap<Any,BookmarkLedger>()
    }
    private val bookmarks=synchronized(bookmarkLedgers) {
        bookmarkLedgers.getOrPut(bookmarkPrefs) {
            // Once a new-format value exists (even an empty array), never fall back
            // to the legacy shelf. An unreadable new value is a real failure.
            BookmarkLedger(runCatching {
                if(bookmarkPrefs.contains("saved")) bookmarkPrefs.getString("saved",null)
                else prefs.getString("saved","[]")
            }.getOrNull())
        }
    }
    var english: Boolean
        get() = prefs.getBoolean("english", false)
        set(value) { prefs.edit().putBoolean("english", value).apply() }

    private fun Page.json() = JSONObject().put("link", link).put("title", title).put("note", note)
    private fun decode(obj: JSONObject?): Page? {
        val link = Site.studyLink(obj?.optString("link")) ?: return null
        return Page(link, obj!!.optString("title").take(120), obj.optString("note").take(5000))
    }

    val recent: Page? get() = runCatching {
        decode(JSONObject(prefs.getString("last", "")!!))
    }.getOrNull()

    private fun visitPage(url:String?,title:String?):Page? {
        val clean=Site.studyLink(url) ?: return null
        val name=localizedTitle(clean,english) ?: title?.takeIf {it.isNotBlank() && !it.startsWith("http")}
            ?.substringBefore(" | ")?.take(120) ?: if(english) "Study page" else "পাঠের পাতা"
        return Page(clean,name)
    }

    // Retain the 0.4 preference format and its data. Legacy unscoped private history
    // cannot be attributed safely, so the playback UI uses only the verified session.
    fun visit(url:String?,title:String?) {
        visitPage(url,title)?.let { prefs.edit().putString("last",it.json().toString()).apply() }
    }
    fun clearRecent() { prefs.edit().remove("last").remove("last-public").apply() }

    internal fun historyTicket()=PrivateStudySession.ticket()
    internal fun historyIsCurrent(ticket:Long)=PrivateStudySession.current(ticket)
    internal fun resetPrivateHistory(expected:Long?=null)=PrivateStudySession.invalidate(expected)
    internal fun playbackRecent():Page? = PrivateStudySession.recent() ?: runCatching {
        decode(JSONObject(prefs.getString("last-public","")!!))
    }.getOrNull()?.takeIf { Student.preview(it.link)!=null }
        ?: recent?.takeIf { Student.preview(it.link)!=null }

    internal fun visitPlayback(url:String?,title:String?,ticket:Long) {
        val item=visitPage(url,title) ?: return
        if(Student.preview(item.link)!=null) {
            prefs.edit().putString("last-public",item.json().toString()).apply()
            PrivateStudySession.publicVisit(ticket)
        } else if(Student.lesson(item.link)==item.link) PrivateStudySession.visit(ticket,item)
    }
    internal fun playbackPosition(link:String,ticket:Long):Int=
        if(Student.preview(link)!=null) position(link)
        else if(Student.lesson(link)==link) PrivateStudySession.position(ticket,link) else 0

    internal fun savePlaybackPosition(link:String,value:Int,ticket:Long) {
        if(Student.preview(link)!=null) savePosition(link,value)
        else if(Student.lesson(link)==link) PrivateStudySession.save(ticket,link,value)
    }

    // A restored or older shelf may contain a wrong type or an impossible seek target.
    // Ignore only that checkpoint; the next ordinary save replaces it.
    fun position(link:String):Int = try {
        prefs.getInt("seconds:$link",0).takeIf { it in 0..86400 } ?: 0
    } catch (_:ClassCastException) { 0 }
    fun savePosition(link:String,seconds:Int) {
        if(Student.isMedia(link)) prefs.edit().putInt("seconds:$link",seconds.coerceIn(0,86400)).apply()
    }
    fun clearPosition() {
        val edit=prefs.edit()
        prefs.all.keys.filter { it.startsWith("seconds:") }.forEach { edit.remove(it) }
        edit.apply()
    }

    // A missing shelf is empty; an unreadable shelf is not. Never expose the
    // process-cached candidate until the writer confirms its disk publication.
    private fun shelfData(): JSONArray? = runCatching {
        val raw = bookmarks.confirmed ?: return null
        val tokens = org.json.JSONTokener(raw)
        val data = JSONArray(tokens)
        data.takeIf { tokens.nextClean() == '\u0000' }
    }.getOrNull()

    fun all(): List<Page> = shelfData()?.let { data ->
        (0 until data.length()).mapNotNull { decode(data.optJSONObject(it)) }
    }.orEmpty()

    private fun JSONArray.matches(index: Int, link: String) =
        Site.studyLink(optJSONObject(index)?.optString("link")) == link

    // Callers run these synchronous disk-confirming methods on a worker.
    // A worker serializes edits from both activities; UI readback never takes its lock.
    fun save(page: Page): Boolean {
        if(Looper.myLooper()==Looper.getMainLooper()) return false
        val link = Site.studyLink(page.link) ?: return false
        return synchronized(bookmarks) {
            if(bookmarks.unresolved) return@synchronized false
            val data = shelfData() ?: return@synchronized false
            val item = page.copy(link = link, title = page.title.trim().take(120), note = page.note.trim().take(5000))
            val existing = (0 until data.length()).firstOrNull { data.matches(it, link) }
                ?.let { data.optJSONObject(it) }
            val arr = JSONArray().put(existing?.put("link", item.link)?.put("title", item.title)?.put("note", item.note) ?: item.json())
            for (i in 0 until data.length()) if (!data.matches(i, link)) arr.put(data.opt(i))
            writeBookmarks(arr)
        }
    }

    fun remove(link: String): Boolean {
        if(Looper.myLooper()==Looper.getMainLooper()) return false
        val clean = Site.studyLink(link) ?: return false
        return synchronized(bookmarks) {
            if(bookmarks.unresolved) return@synchronized false
            val data = shelfData() ?: return@synchronized false
            if ((0 until data.length()).none { data.matches(it, clean) }) return@synchronized true
            val arr = JSONArray()
            for (i in 0 until data.length()) if (!data.matches(i, clean)) arr.put(data.opt(i))
            writeBookmarks(arr)
        }
    }

    // Under bookmarks writer lock, on a worker. Do not write back a guessed
    // rollback after a negative/exceptional result. Keep the confirmed snapshot and
    // refuse subsequent bookmark writes in this process until a cold read.
    private fun writeBookmarks(arr: JSONArray):Boolean {
        val candidate=arr.toString()
        val confirmed=try {
            bookmarkPrefs.edit().putString("saved",candidate).commit()
        } catch(_:Exception) { false }
        if(confirmed) bookmarks.confirmed=candidate else bookmarks.unresolved=true
        return confirmed
    }
}
