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
private const val BOOKMARK_MIGRATION_MARKER="bookmark-migration-v1"
private enum class BookmarkMigration { Legacy, Prepared, Ready, Blocked }
private class BookmarkLedger(initial:String?,migration:BookmarkMigration) {
    @Volatile var confirmed=initial
    var phase=migration // only under the writer lock (this object)
    var unresolved=false
}
private fun bookmarkArray(raw:String?):JSONArray? = runCatching {
    val tokens=org.json.JSONTokener(raw ?: return null)
    val data=JSONArray(tokens)
    data.takeIf { tokens.nextClean() == '\u0000' }
}.getOrNull()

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
            initialBookmarks()
        }
    }
    private fun legacyRaw():String?=runCatching { prefs.getString("saved","[]") }.getOrNull()
    private fun marker():String?=runCatching { prefs.getString(BOOKMARK_MIGRATION_MARKER,null) }.getOrNull()
    private fun initialBookmarks():BookmarkLedger {
        val legacy=legacyRaw()
        val target=runCatching { bookmarkPrefs.getString("saved",null) }.getOrNull()
        val validTarget=target?.takeIf { bookmarkArray(it)!=null }
        val hasTarget=bookmarkPrefs.contains("saved") || bookmarkPrefs.all.isNotEmpty()
        if(!prefs.contains(BOOKMARK_MIGRATION_MARKER)) {
            // An unmarked but present target has ambiguous provenance (e.g. partial
            // restore or earlier candidate). Keep both copies; do not allow edits.
            if(hasTarget) return BookmarkLedger(validTarget,BookmarkMigration.Blocked)
            return BookmarkLedger(legacy?.takeIf { bookmarkArray(it)!=null },
                if(bookmarkArray(legacy)!=null) BookmarkMigration.Legacy else BookmarkMigration.Blocked)
        }
        // Any marker means a migration attempt once existed. Missing/corrupt target
        // cannot silently resurrect legacy data, including after a partial restore.
        if(validTarget==null) return BookmarkLedger(null,BookmarkMigration.Blocked)
        return when(marker()) {
            "prepared" -> BookmarkLedger(validTarget,
                if(legacy==validTarget) BookmarkMigration.Prepared else BookmarkMigration.Blocked)
            "done" -> BookmarkLedger(validTarget,
                if(!prefs.contains("saved")) BookmarkMigration.Ready else BookmarkMigration.Blocked)
            else -> BookmarkLedger(validTarget,BookmarkMigration.Blocked)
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
    private fun shelfData(): JSONArray? = bookmarkArray(bookmarks.confirmed)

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
            if(bookmarks.unresolved || bookmarks.phase==BookmarkMigration.Blocked) return@synchronized false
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
            if(bookmarks.unresolved || bookmarks.phase==BookmarkMigration.Blocked) return@synchronized false
            val data = shelfData() ?: return@synchronized false
            if ((0 until data.length()).none { data.matches(it, clean) }) return@synchronized true
            val arr = JSONArray()
            for (i in 0 until data.length()) if (!data.matches(i, clean)) arr.put(data.opt(i))
            writeBookmarks(arr)
        }
    }

    private fun failedBookmarkWrite():Boolean {
        bookmarks.unresolved=true
        return false
    }
    private fun commitConfirmed(write:()->Boolean):Boolean =
        try { write() } catch(_:Exception) { false }

    // Finish a *copy of the prior confirmed snapshot* before applying the user's
    // requested edit. Three separate positive commits, no cross-file atomicity
    // claim. On uncertainty preserve existing data; a cold process can only
    // resume when the prepared copies are both present and byte-identical.
    private fun ensureBookmarkMigration():Boolean {
        if(bookmarks.unresolved || bookmarks.phase==BookmarkMigration.Blocked) return false
        if(bookmarks.phase==BookmarkMigration.Ready) {
            if(marker()!="done" || prefs.contains("saved")) return failedBookmarkWrite()
            return true
        }
        val prior=bookmarks.confirmed ?: return failedBookmarkWrite()
        if(bookmarks.phase==BookmarkMigration.Legacy) {
            if(prefs.contains(BOOKMARK_MIGRATION_MARKER) || bookmarkPrefs.all.isNotEmpty() ||
                legacyRaw()!=prior) return failedBookmarkWrite()
            // Marker first, leave legacy untouched. A missing target after this
            // boundary is ambiguous and deliberately blocked on cold reopen.
            if(!commitConfirmed { prefs.edit().putString(BOOKMARK_MIGRATION_MARKER,"prepared").commit() })
                return failedBookmarkWrite()
            // Copy the exact raw original (not the new user mutation).
            if(!commitConfirmed { bookmarkPrefs.edit().putString("saved",prior).commit() })
                return failedBookmarkWrite()
            bookmarks.phase=BookmarkMigration.Prepared
        }
        // Only finalize an unchanged prepared copy. A modified legacy shelf,
        // including an old-version writer, must be reconciled rather than removed.
        if(marker()!="prepared" || legacyRaw()!=prior ||
            runCatching { bookmarkPrefs.getString("saved",null) }.getOrNull()!=prior)
            return failedBookmarkWrite()
        // Same legacy-file edit, after a positive copy commit or cold recovered copy.
        // A negative result may have changed the cached map, so acknowledge no
        // user edit. Later unrelated legacy writes cannot erase the copied target.
        if(!commitConfirmed {
            prefs.edit().remove("saved").putString(BOOKMARK_MIGRATION_MARKER,"done").commit()
        }) return failedBookmarkWrite()
        bookmarks.phase=BookmarkMigration.Ready
        return true
    }

    // Under bookmarks writer lock, on a worker. Never guess rollback after a
    // negative result; publish the requested change only after confirmation.
    private fun writeBookmarks(arr: JSONArray):Boolean {
        if(!ensureBookmarkMigration()) return false
        val candidate=arr.toString()
        if(!commitConfirmed { bookmarkPrefs.edit().putString("saved",candidate).commit() })
            return failedBookmarkWrite()
        bookmarks.confirmed=candidate
        return true
    }
}
