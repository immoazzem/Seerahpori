package dev.mh.seerahpori

import android.content.Context
import java.io.File
import org.json.JSONArray

// Each phase runs in a fresh process. Only the backing preference adapter is synthetic.
fun main(args:Array<String>) {
    val ctx=Context(File(args[1]))
    val raw=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
    val store=StudyStore(ctx)
    val c=courses.first()
    val a=c.preview(c.samples[0])
    val b=c.preview(c.samples[1])
    val first=Page(a,"প্রথম পাঠ","নোট: \"ক\" \\ খ\nদ্বিতীয় লাইন 📚")
    val other=Page(b,"Second preview","Leave this note alone")
    val updated=Page(a,"Revised first","নতুন নোট\nkeep \"quotes\" and 📚")
    fun rows()=store.all()
    fun persisted()=JSONArray(raw.getString("saved",null))
    fun neighbors()=check(store.english && store.playbackPosition(b,store.historyTicket())==29)
    when(args[0]) {
        "create" -> {
            check(rows().isEmpty())
            store.english=true
            store.savePlaybackPosition(b,29,store.historyTicket())
            store.save(other)
            store.save(first.copy(title="  "+first.title+"  ",note="\n"+first.note+"  "))
            check(rows()==listOf(first,other))
            val p=persisted();check(p.length()==2 && p.getJSONObject(0).getString("note")==first.note)
            neighbors()
        }
        "reopen-and-edit" -> {
            check(rows()==listOf(first,other)); neighbors()
            store.save(updated.copy(link=a+"?view=summary#example"))
            check(rows()==listOf(updated,other))
            val p=persisted()
            check(p.length()==2 && p.getJSONObject(0).getString("link")==a)
            check(p.getJSONObject(1).getString("note")==other.note)
        }
        "changed-title-and-limits" -> {
            check(rows()==listOf(updated,other)); neighbors()
            store.save(other.copy(title="T".repeat(121),note="x".repeat(5001)))
            check(rows()==listOf(Page(b,"T".repeat(120),"x".repeat(5000)),updated))
            check(persisted().getJSONObject(1).getString("note")==updated.note)
        }
        "remove-one" -> {
            check(rows()==listOf(Page(b,"T".repeat(120),"x".repeat(5000)),updated))
            store.remove(b); check(rows()==listOf(updated)); neighbors()
            store.remove(b); check(rows()==listOf(updated)); neighbors()
        }
        "reset-history" -> {
            val prior=store.historyTicket()
            store.resetPrivateHistory(prior)
            check(!store.historyIsCurrent(prior))
            check(rows()==listOf(updated)); neighbors()
        }
        "remove-last" -> {
            check(rows()==listOf(updated));store.remove(a)
            check(rows().isEmpty() && persisted().length()==0);neighbors()
        }
        "reopen-empty" -> {
            check(rows().isEmpty() && persisted().length()==0); neighbors()
        }
        else -> error("unknown phase")
    }
    println("PASS "+args[0]+" bookmarkCount="+rows().size)
}
