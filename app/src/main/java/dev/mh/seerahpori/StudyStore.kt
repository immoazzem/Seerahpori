package dev.mh.seerahpori

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Page(val link: String, val title: String, val note: String = "")

class StudyStore(context: Context) {
    private val prefs = context.getSharedPreferences("shelf", Context.MODE_PRIVATE)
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

    fun all(): List<Page> = runCatching {
        val data = JSONArray(prefs.getString("saved", "[]"))
        (0 until data.length()).mapNotNull { decode(data.optJSONObject(it)) }
    }.getOrDefault(emptyList())

    fun save(page: Page) {
        val link = Site.studyLink(page.link) ?: return
        val item = page.copy(link = link, title = page.title.trim().take(120), note = page.note.trim().take(5000))
        write(listOf(item) + all().filterNot { it.link == link })
    }
    fun remove(link: String) = write(all().filterNot { it.link == link })
    private fun write(entries: List<Page>) {
        val arr = JSONArray()
        entries.forEach { arr.put(it.json()) }
        prefs.edit().putString("saved", arr.toString()).apply()
    }
}
