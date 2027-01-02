package dev.mh.seerahpori

import android.content.Context
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

private var failed=0
private fun observe(name:String,value:Boolean) {
    println((if(value) "PASS " else "FAIL ")+name)
    if(!value) failed++
}
fun main(args:Array<String>) {
    val base=File(args[0]).apply { mkdirs() }
    val c=courses.first()
    val a=c.preview(c.samples[0]); val b=c.preview(c.samples[1])
    val page=Page(a,"Updated title","নতুন নোট")
    fun fixture(tag:String)=Context(File(base,tag+".properties"))
    fun row(link:String,title:String,note:String)=JSONObject().put("link",link).put("title",title).put("note",note)
    fun mixed()=JSONArray()
        .put(row(a,"Old title","Original").put("extra",JSONObject().put("keep","first-extra")))
        .put("unknown record")
        .put(JSONObject().put("kind","future-record").put("payload","opaque data"))
        .put(row(b,"Neighbor","Neighbor note").put("extra",JSONObject().put("keep","neighbor-extra")))
    fun hasOpaque(arr:JSONArray):Boolean=(0 until arr.length()).any { arr.opt(it)=="unknown record" } &&
        (0 until arr.length()).any { arr.optJSONObject(it)?.optString("payload")=="opaque data" }
    fun find(arr:JSONArray,link:String):JSONObject?=(0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.firstOrNull { it.optString("link")==link }
    fun assertMixed(tag:String,removing:Boolean) {
        val ctx=fixture(tag)
        val raw=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        val original=mixed()
        raw.edit().putString("saved",original.toString()).putInt("seconds:"+b,29).putBoolean("english",true).apply()
        val store=StudyStore(ctx)
        check(store.all().size==2)
        val result:Any?=if(removing) store.remove(a) else store.save(page)
        val after=JSONArray(raw.getString("saved",null))
        val reopened=StudyStore(ctx)
        observe(tag+"-visible-records",if(removing) reopened.all()==listOf(Page(b,"Neighbor","Neighbor note")) else reopened.all()==listOf(page,Page(b,"Neighbor","Neighbor note")))
        observe(tag+"-opaque-rows",hasOpaque(after))
        observe(tag+"-neighbor-fields",find(after,b)?.optJSONObject("extra")?.optString("keep")=="neighbor-extra")
        if(!removing) observe(tag+"-selected-extra-field",find(after,a)?.optJSONObject("extra")?.optString("keep")=="first-extra")
        observe(tag+"-operation-reported-success",result==true)
        observe(tag+"-unrelated-prefs",reopened.english && reopened.position(b)==29)
    }
    assertMixed("mixed-save",false);assertMixed("mixed-delete",true)
    for (tag in listOf("malformed-save","malformed-delete","wrong-type-save","wrong-type-delete")) {
        val ctx=fixture(tag)
        val raw=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        val wrongType=tag.startsWith("wrong-type")
        val unreadable="[{broken retained old data"
        if(wrongType) raw.edit().putInt("saved",761).apply() else raw.edit().putString("saved",unreadable).apply()
        raw.edit().putInt("seconds:"+b,29).putBoolean("english",true).apply()
        val store=StudyStore(ctx)
        check(store.all().isEmpty())
        val result:Any?=if(tag.endsWith("save")) store.save(page) else store.remove(a)
        val unchanged=if(wrongType) runCatching {raw.getInt("saved",-1)==761}.getOrDefault(false)
                      else raw.getString("saved",null)==unreadable
        observe(tag+"-preserved",unchanged)
        observe(tag+"-reported-no-mutation",result==false)
        observe(tag+"-unrelated-prefs",store.english && store.position(b)==29)
    }
    println("preservation failures="+failed)
    check(failed==0) { "$failed bookmark preservation assertions failed" }
}
