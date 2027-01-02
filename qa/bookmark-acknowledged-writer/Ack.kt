package dev.mh.seerahpori

import android.content.Context
import android.content.Gate
import android.content.Prefs
import android.os.Looper
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.json.JSONArray
import org.json.JSONObject

private var failed=0
private var total=0
private fun observe(name:String,value:Boolean) {
    total++;if(!value)failed++
    println((if(value)"PASS " else "FAIL ")+name)
}
private val c=courses.first()
private val a=c.preview(c.samples[0])
private val b=c.preview(c.samples[1])
private val oldA=Page(a,"Original","আগের নোট")
private val oldB=Page(b,"Neighbor","keep")
private val newA=Page(a,"Changed name","নতুন বাংলা নোট\n\"quote\" 📚")
private val newB=Page(b,"Changed neighbor","another edit")
private fun row(page:Page)=JSONObject().put("link",page.link).put("title",page.title).put("note",page.note)
private fun seedRaw()=JSONArray().put(row(oldA).put("ext","selected-extra"))
    .put(JSONObject().put("kind","unknown").put("payload","opaque-neighbor"))
    .put(row(oldB).put("ext","neighbor-extra")).toString()
private class Fixture(root:File,tag:String,migrated:Boolean=false) {
    val ctx=Context(File(root,tag+".prefs"))
    val legacy=ctx.getSharedPreferences("shelf",0)
    val target=ctx.getSharedPreferences("bookmarks-v1",0)
    val original=seedRaw()
    init {
        check(legacy.edit().putString("saved",original).putBoolean("english",true).putInt("seconds:"+b,29).commit())
        if(migrated) check(target.edit().putString("saved",original).commit())
    }
    fun store()=StudyStore(ctx)
    fun gate(mode:String)=Gate(mode).also { legacy.gate=it;target.gate=it }
    fun snapshot(p:Prefs,expected:List<Page>):Boolean {
        val raw=p.diskString("saved",null)?:return false
        val arr=JSONArray(raw)
        val objs=(0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        return objs.any { it.optString("payload")=="opaque-neighbor" } &&
            objs.singleOrNull { it.optString("link")==b }?.optString("ext")=="neighbor-extra" &&
            (if(expected.any { it.link==a }) objs.singleOrNull { it.optString("link")==a }?.optString("ext")=="selected-extra" else objs.none { it.optString("link")==a }) &&
            objs.filter { it.has("link") }.map { Page(it.getString("link"),it.getString("title"),it.getString("note")) }.toSet()==expected.toSet()
    }
}
private fun mutation(store:StudyStore,which:String)=if(which=="save")store.save(newA) else store.remove(a)
private fun expected(which:String)=if(which=="save")listOf(newA,oldB) else listOf(oldB)
private class Worker(block:()->Boolean) {
    val done=CountDownLatch(1)
    val result=AtomicReference<Boolean?>()
    val error=AtomicReference<Throwable?>()
    val thread=Thread {
        try { result.set(block()) } catch(t:Throwable) { error.set(t) } finally { done.countDown() }
    }.apply { isDaemon=true;start() }
    fun join():Boolean? { check(done.await(12,TimeUnit.SECONDS));error.get()?.let {throw it};return result.get() }
}
fun main(args:Array<String>) {
    val root=File(args[0]).apply { mkdirs() }
    if(args.getOrNull(1)=="cold") {
        fun open(tag:String)=StudyStore(Context(File(root,tag+".prefs")))
        observe("cold-deferred-save",open("deferred-save").all()==listOf(newA,oldB))
        observe("cold-deferred-delete",open("deferred-delete").all()==listOf(oldB))
        for(which in listOf("save","delete"))for(mode in listOf("first","existing")) {
            val app=open("failure-$which-$mode")
            observe("cold-failed-$which-$mode-prior",app.all()==listOf(oldA,oldB))
            observe("cold-failed-$which-$mode-unrelated",!app.english && app.position(b)==44)
        }
        observe("cold-concurrent-both",open("concurrent").all().toSet()==setOf(newA,newB))
        observe("cold-empty-not-legacy-fallback",open("remove-all").all().isEmpty())
        observe("cold-malformed-target-not-legacy-fallback",open("malformed-target").all().isEmpty())
        observe("cold-canonical-remaining-note",open("regression-crud").all()==listOf(newA))
        println("cold assertions=$total failures=$failed")
        check(failed==0)
        return
    }
    for(which in listOf("save","delete")) {
        val f=Fixture(root,"deferred-"+which)
        val app=f.store()
        val g=f.gate("hold")
        val worker=Worker { mutation(app,which) }
        check(g.pending.await(5,TimeUnit.SECONDS))
        try {
            // For both adapters, pending boundary was explicitly observed. A
            // commit mode is held at the disk gate until release below.
            observe("deferred-$which-confirming-method",g.method=="commit")
            observe("deferred-$which-no-positive-ack-before-release",!worker.done.await(250,TimeUnit.MILLISECONDS))
            observe("deferred-$which-disk-still-old",f.legacy.diskString("saved",null)==f.original && f.target.diskString("saved",null)==null)
            val visible=AtomicReference<List<Page>?>()
            val probe=Thread { visible.set(f.store().all()) }.apply {isDaemon=true;start()}
            probe.join(800)
            observe("deferred-$which-prior-visible-without-block",!probe.isAlive && visible.get()==listOf(oldA,oldB))
        } finally {g.release.countDown()}
        observe("deferred-$which-positive-after-disk",worker.join()==true && f.snapshot(f.target,expected(which)))
        observe("deferred-$which-legacy-root-untouched",f.legacy.diskString("saved",null)==f.original)
    }

    for(which in listOf("save","delete")) for(migrated in listOf(false,true)) {
        val tag="failure-$which-"+if(migrated)"existing" else "first"
        val f=Fixture(root,tag,migrated)
        val app=f.store()
        val g=f.gate("failure")
        observe("$tag-explicit-failure",mutation(app,which)==false)
        // The simulated API writes memory before returning a negative disk result.
        val changedCached=if(g.method=="commit")f.target.getString("saved",null)!=f.target.diskString("saved",null)
            else f.legacy.getString("saved",null)!=f.legacy.diskString("saved",null)
        observe("$tag-dirty-cached-map-exercised",changedCached)
        observe("$tag-confirmed-view-same-store",app.all()==listOf(oldA,oldB))
        observe("$tag-confirmed-view-fresh-store",f.store().all()==listOf(oldA,oldB))
        val attempts=g.attempts.get()
        observe("$tag-refuses-next-mutation",!f.store().save(newB) && g.attempts.get()==attempts)
        // A different key write may flush the entire cached legacy map on Android.
        // This is why a simple commit(false) flag on the shared shelf is insufficient.
        app.english=false
        app.savePosition(b,44)
        observe("$tag-unrelated-prefs-still-persist",!f.legacy.diskBoolean("english",true) && f.legacy.diskInt("seconds:"+b,0)==44)
        observe("$tag-dirty-candidate-not-flushed",f.legacy.diskString("saved",null)==f.original && f.target.diskString("saved",null)==(if(migrated)f.original else null))
    }

    val multi=Fixture(root,"concurrent")
    val one=multi.store()
    val two=multi.store()
    val gate=multi.gate("hold")
    val w1=Worker {one.save(newA)}
    check(gate.pending.await(5,TimeUnit.SECONDS))
    val entered=CountDownLatch(1)
    val w2=Worker {entered.countDown();two.save(newB)}
    check(entered.await(5,TimeUnit.SECONDS))
    Thread.sleep(200)
    observe("concurrent-only-one-disk-writer-while-held",gate.attempts.get()==1)
    gate.release.countDown()
    observe("concurrent-both-confirmed",w1.join()==true && w2.join()==true)
    observe("concurrent-lossless-two-edits",multi.snapshot(multi.target,listOf(newA,newB)))
    observe("concurrent-both-cold-eligible",multi.legacy.diskString("saved",null)==multi.original)

    val main=Fixture(root,"main")
    val mainStore=main.store()
    Looper.setFakeMain(true)
    try { observe("main-thread-refuses-sync-bookmark-write",!mainStore.save(newA)) }
    finally { Looper.setFakeMain(false) }
    observe("main-thread-no-disk-change",main.legacy.diskString("saved",null)==main.original && main.target.diskString("saved",null)==null)

    val malformed=Fixture(root,"malformed-legacy")
    val bad="[{unreadable synthetic legacy"
    check(malformed.legacy.edit().putString("saved",bad).commit())
    val malformedStore=malformed.store()
    observe("malformed-legacy-retained-and-refused",malformedStore.all().isEmpty() && !malformedStore.save(newA) &&
        malformed.legacy.diskString("saved",null)==bad && malformed.target.diskString("saved",null)==null)
    val badTarget=Fixture(root,"malformed-target")
    check(badTarget.target.edit().putString("saved",bad).commit())
    val badTargetStore=badTarget.store()
    observe("malformed-target-not-legacy-fallback",badTargetStore.all().isEmpty() && !badTargetStore.save(newA) &&
        badTarget.target.diskString("saved",null)==bad && badTarget.legacy.diskString("saved",null)==badTarget.original)

    val migration=Fixture(root,"remove-all")
    val m=migration.store()
    observe("legacy-readable-before-first-mutation",m.all()==listOf(oldA,oldB))
    observe("legacy-migrate-deletes-both",m.remove(a) && m.remove(b) && m.all().isEmpty())
    val result=runCatching { JSONArray(migration.target.diskString("saved",null)).length()==1 }.getOrDefault(false)
    observe("empty-visible-is-not-fallback-opaque-still-present",result && migration.legacy.diskString("saved",null)==migration.original)
    val wrongLegacy=Fixture(root,"wrong-legacy")
    check(wrongLegacy.legacy.edit().putInt("saved",761).commit())
    val wrongLegacyStore=wrongLegacy.store()
    observe("wrong-type-legacy-refused",wrongLegacyStore.all().isEmpty() && !wrongLegacyStore.remove(a) &&
        wrongLegacy.legacy.diskInt("saved",0)==761 && wrongLegacy.target.diskString("saved",null)==null)
    val wrongTarget=Fixture(root,"wrong-target")
    check(wrongTarget.target.edit().putInt("saved",761).commit())
    val wrongTargetStore=wrongTarget.store()
    observe("wrong-type-target-not-fallback",wrongTargetStore.all().isEmpty() && !wrongTargetStore.save(newA) &&
        wrongTarget.target.diskInt("saved",0)==761 && wrongTarget.legacy.diskString("saved",null)==wrongTarget.original)

    val crud=Fixture(root,"regression-crud")
    val seed=JSONArray(crud.original).put("opaque scalar").toString()
    check(crud.legacy.edit().putString("saved",seed).commit())
    val notes=crud.store()
    observe("legacy-canonical-edit-no-duplicate",notes.save(newA.copy(link=a+"?view=summary#fixture")) && notes.all()==listOf(newA,oldB))
    observe("legacy-bengali-exact-lossless",crud.snapshot(crud.target,listOf(newA,oldB)))
    val limited=Page(b,"T".repeat(120),"x".repeat(5000))
    observe("bounded-edit",notes.save(Page(b,"T".repeat(121),"x".repeat(5001))) && notes.all()==listOf(limited,newA))
    notes.resetPrivateHistory()
    observe("history-reset-keeps-bookmarks",notes.all()==listOf(limited,newA))
    observe("remove-one-and-repeat",notes.remove(b) && notes.remove(b) && notes.all()==listOf(newA))
    val remaining=JSONArray(crud.target.diskString("saved",null))
    observe("opaque-scalar-remains", (0 until remaining.length()).any { remaining.opt(it)=="opaque scalar" })
    observe("neighbor-prefs-prior-intact",notes.english && notes.position(b)==29 && crud.legacy.diskString("saved",null)==seed)
    println("assertions=$total failures=$failed")
    check(failed==0) { "$failed/$total acknowledgment assertions failed" }
}
