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

    fun visit(url: String?, title: String?) {
        val clean = Site.studyLink(url) ?: return
        val name = localizedTitle(clean, english) ?: title?.takeIf { it.isNotBlank() && !it.startsWith("http") }
            ?.substringBefore(" | ")?.take(120) ?: if (english) "Study page" else "পাঠের পাতা"
        prefs.edit().putString("last", Page(clean, name).json().toString()).apply()
    }
    fun clearRecent() { prefs.edit().remove("last").apply() }

    fun position(link:String)=prefs.getInt("seconds:$link",0)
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
