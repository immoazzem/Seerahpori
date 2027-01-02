package dev.mh.seerahpori
import android.content.Context
import java.io.File

fun main(args:Array<String>) {
    val mode=args[0]; val ctx=Context(File(args[1]))
    val raw=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
    val store=StudyStore(ctx); val ticket=store.historyTicket()
    val a=courses[0].let { it.preview(it.samples[0]) }
    val b=courses[0].let { it.preview(it.samples[1]) }
    val wrong=courses[1].url+"/preview/"+courses[0].samples[0].id
    val unknown=courses[0].url+"/preview/unknown-fixture"
    val privateLink=Site.ROOT+"/learn/example/example"
    fun get(key:String)=store.playbackPosition(key,ticket)
    fun save(key:String,n:Int)=store.savePlaybackPosition(key,n,ticket)
    when(mode) {
        "seed" -> {
            check(get(a)==0 && get(b)==0)
            save(a,73); save(b,26); save(wrong,99); save(unknown,125)
            check(raw.getInt("seconds:"+a,-1)==73 && raw.getInt("seconds:"+b,-1)==26)
            check("seconds:"+wrong !in raw.all && "seconds:"+unknown !in raw.all)
            save(privateLink,57);check(get(privateLink)==57 && "seconds:"+privateLink !in raw.all)
            raw.edit().putString("saved","untouched-bookmark-sentinel").apply()
        }
        "reopen" -> {
            check(get(a)==73 && get(b)==26 && get(wrong)==0 && get(unknown)==0 && get(privateLink)==0)
            save(a,-42);check(get(a)==0);save(a,86401);check(get(a)==86400)
            save(a,0);check(get(a)==0 && get(b)==26)
        }
        "string","negative","oversized" -> {
            // No guessing or coercing a corrupted old position into a seek request.
            when(mode) {
                "string" -> raw.edit().putString("seconds:"+a,"73").apply()
                "negative" -> raw.edit().putInt("seconds:"+a,-19).apply()
                "oversized" -> raw.edit().putInt("seconds:"+a,Int.MAX_VALUE).apply()
            }
            val outcome=runCatching { get(a) }
            val result=outcome.fold({ it.toString() },{ it.javaClass.simpleName })
            println("invalid="+mode+" actual="+result+" expected=0")
            check(get(b)==26 && raw.getString("saved",null)=="untouched-bookmark-sentinel")
            if(args.getOrNull(2)=="baseline") {
                check(result==mapOf("string" to "ClassCastException","negative" to "-19","oversized" to "2147483647").getValue(mode))
            } else {
                check(outcome.getOrThrow()==0)
                save(a,31);check(get(a)==31 && get(b)==26)
            }
        }
        "clear" -> {
            store.clearPosition(); check(get(a)==0 && get(b)==0 && raw.all.keys.none { it.startsWith("seconds:") })
            check(raw.getString("saved",null)=="untouched-bookmark-sentinel")
        }
        else -> error("unknown phase")
    }
    println("PASS "+mode)
}
