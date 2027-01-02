package dev.mh.seerahpori

import android.content.Context
import android.content.Prefs
import android.content.Gate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

private const val MARKER="bookmark-migration-v1"
private val course=courses.first()
private val a=course.preview(course.samples[0])
private val b=course.preview(course.samples[1])
private val oldA=Page(a,"Old title","পুরোনো নোট")
private val oldB=Page(b,"Neighbor","keep this")
private val newA=Page(a,"Changed title","নতুন নোট\n\"quoted\" 📚")
private val newB=Page(b,"Second edit","do not lose")
private fun row(p:Page,ext:String)=JSONObject().put("link",p.link).put("title",p.title).put("note",p.note).put("extension",ext)
private fun raw(first:Page=oldA)=JSONArray().put(row(first,"selected-extra"))
    .put(JSONObject().put("kind","future").put("payload","opaque")).put("opaque scalar")
    .put(row(oldB,"neighbor-extra")).toString()
private val original=raw()
private val changed=raw(newA)
private var failures=0
private var assertions=0
private fun expect(label:String,value:Boolean) {
    assertions++;if(!value)failures++
    println((if(value)"PASS " else "FAIL ")+label)
}
private class Fixture(root:File,tag:String) {
    val ctx=Context(File(root,tag+".properties"))
    val legacy=ctx.getSharedPreferences("shelf",0)
    val target=ctx.getSharedPreferences("bookmarks-v1",0)
    fun store()=StudyStore(ctx)
    fun seed(marker:String?=null,legacyRaw:String?=original,targetRaw:String?=null) {
        check(legacy.all.isEmpty() && target.all.isEmpty())
        val data=legacy.edit().putBoolean("english",true).putInt("seconds:"+b,29)
        if(legacyRaw!=null)data.putString("saved",legacyRaw)
        if(marker!=null)data.putString(MARKER,marker)
        check(data.commit())
        if(targetRaw!=null)check(target.edit().putString("saved",targetRaw).commit())
    }
    fun marker()=runCatching { legacy.diskString(MARKER,null) }.getOrNull()
    fun shadow()=runCatching {legacy.diskString("saved",null)}.getOrNull()
    fun actual()=runCatching {target.diskString("saved",null)}.getOrNull()
    fun snapshot(expected:List<Page>):Boolean=runCatching {
        val arr=JSONArray(actual())
        val rows=(0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        rows.any { it.optString("payload")=="opaque" } &&
            (0 until arr.length()).any { arr.opt(it)=="opaque scalar" } &&
            rows.singleOrNull { it.optString("link")==b }?.optString("extension")=="neighbor-extra" &&
            (if(expected.any {it.link==a})rows.singleOrNull {it.optString("link")==a}?.optString("extension")=="selected-extra" else rows.none {it.optString("link")==a}) &&
            rows.filter {it.has("link")}.map {Page(it.getString("link"),it.getString("title"),it.getString("note"))}.toSet()==expected.toSet()
    }.getOrDefault(false)
    fun prefsOld()=legacy.diskBoolean("english",false) && legacy.diskInt("seconds:"+b,0)==29
    fun prefsNew()=!legacy.diskBoolean("english",true) && legacy.diskInt("seconds:"+b,0)==44
}
private fun stop(boundary:String):Nothing {
    println("HALT at "+boundary);System.out.flush()
    Runtime.getRuntime().halt(77)
    error("halt returned")
}
private fun Fixture.inject(boundary:String,whenPhase:String,halt:Boolean) {
    fun hit(ops:Map<String,String?>):Boolean=when(boundary) {
        "prepared" -> ops[MARKER]=="s:prepared"
        "cleanup" -> ops[MARKER]=="s:done" && ops.containsKey("saved") && ops["saved"]==null
        "copy" -> ops["saved"]=="s:"+original
        "mutation" -> ops.containsKey("saved") && ops["saved"]!="s:"+original
        else -> error("Unknown boundary")
    }
    val prefs=if(boundary in listOf("prepared","cleanup"))legacy else target
    prefs.commitHook={ops,phase->
        if(phase==whenPhase && hit(ops)) {
            if(halt)stop(boundary+"-"+phase)
            false
        } else true
    }
}

private fun writer(f:Fixture,tag:String) {
    if(tag.startsWith("crash-")) {
        f.seed()
        val boundary=tag.removePrefix("crash-").substringBeforeLast("-")
        val phase=if(tag.endsWith("-before"))"after-memory" else "after-disk"
        f.inject(boundary,phase,true)
        f.store().save(newA)
        error("Halt boundary not reached")
    }
    when(tag) {
        "happy-save","happy-delete" -> {
            f.seed()
            val s=f.store()
            expect("$tag-accepted",if(tag.endsWith("save"))s.save(newA) else s.remove(a))
            expect("$tag-marker-durable",f.marker()=="done")
            expect("$tag-legacy-shadow-removed",f.shadow()==null)
            expect("$tag-lossless-target",f.snapshot(if(tag.endsWith("save"))listOf(newA,oldB) else listOf(oldB)))
            expect("$tag-unrelated-preserved",f.prefsOld())
        }
        "fail-prepared","fail-copy","fail-cleanup","fail-cleanup-flush","fail-mutation" -> {
            f.seed()
            val point=tag.removePrefix("fail-").substringBefore("-")
            f.inject(point,"after-memory",false)
            val s=f.store()
            expect("$tag-no-ack",!s.save(newA))
            expect("$tag-last-confirmed-view",s.all()==listOf(oldA,oldB))
            expect("$tag-next-mutation-refused",!s.save(newB))
            expect("$tag-no-user-mutation-on-disk",f.actual()==null || f.snapshot(listOf(oldA,oldB)))
            if(tag in listOf("fail-prepared","fail-cleanup-flush","fail-mutation")) {
                s.english=false;s.savePosition(b,44)
                expect("$tag-unrelated-writes-still-work",f.prefsNew())
            } else expect("$tag-unrelated-untouched",f.prefsOld())
            expect("$tag-original-still-somewhere",f.shadow()==original || f.snapshot(listOf(oldA,oldB)))
        }
        "held-user-save" -> {
            f.seed("done",null,original)
            val gate=Gate("hold");f.target.gate=gate
            val s=f.store()
            val result=AtomicReference<Boolean?>()
            val done=CountDownLatch(1)
            val writer=Thread { try { result.set(s.save(newA)) } finally {done.countDown()} }.apply {isDaemon=true;start()}
            check(gate.pending.await(5,TimeUnit.SECONDS))
            try {
                expect("held-mutation-no-ack",!done.await(200,TimeUnit.MILLISECONDS))
                expect("held-mutation-old-disk",f.actual()==original)
                val observed=AtomicReference<List<Page>?>()
                val probe=Thread {observed.set(f.store().all())}.apply {isDaemon=true;start()}
                probe.join(800)
                expect("held-mutation-visible-old-without-block",!probe.isAlive&&observed.get()==listOf(oldA,oldB))
            } finally {gate.release.countDown()}
            writer.join(10000)
            expect("held-mutation-ack-after-commit",!writer.isAlive&&result.get()==true&&f.snapshot(listOf(newA,oldB)))
        }
        "concurrent-first-migration" -> {
            f.seed()
            val staged=CountDownLatch(1);val release=CountDownLatch(1)
            val attempts=AtomicInteger()
            f.target.commitHook={ops,phase->
                if(phase=="after-memory"&&"saved" in ops) {
                    attempts.incrementAndGet()
                    if(ops["saved"]=="s:"+original) {staged.countDown();check(release.await(10,TimeUnit.SECONDS))}
                }
                true
            }
            val one=f.store();val two=f.store()
            val result1=AtomicReference<Boolean?>();val result2=AtomicReference<Boolean?>()
            val first=Thread {result1.set(one.save(newA))}.apply {isDaemon=true;start()}
            check(staged.await(5,TimeUnit.SECONDS))
            val entering=CountDownLatch(1)
            val second=Thread {entering.countDown();result2.set(two.save(newB))}.apply {isDaemon=true;start()}
            check(entering.await(5,TimeUnit.SECONDS));Thread.sleep(200)
            expect("concurrent-migration-only-copy-staged",attempts.get()==1&&f.marker()=="prepared"&&f.actual()==null)
            release.countDown();first.join(10000);second.join(10000)
            expect("concurrent-migration-both-confirmed",!first.isAlive&&!second.isAlive&&result1.get()==true&&result2.get()==true)
            expect("concurrent-migration-lossless-both-edits",f.marker()=="done"&&f.shadow()==null&&f.snapshot(listOf(newA,newB)))
        }
        "migrate-remove-both" -> {
            f.seed();val s=f.store()
            expect("remove-both-confirmed",s.remove(a)&&s.remove(b)&&s.all().isEmpty())
            val arr=JSONArray(f.actual())
            expect("remove-both-opaque-remain-and-shadow-gone",arr.length()==2&&f.marker()=="done"&&f.shadow()==null)
        }
        "done-missing" -> f.seed("done",original,null)
        "done-corrupt" -> f.seed("done",original,"[{malformed target")
        "done-wrong-type" -> {
            f.seed("done",original,null);check(f.target.edit().putInt("saved",761).commit())
        }
        "prepared-conflict" -> f.seed("prepared",original,changed)
        "done-downgrade" -> f.seed("done",original,changed)
        "unmarked-divergent" -> f.seed(null,original,changed)
        "authoritative-empty" -> f.seed("done",null,"[]")
        "malformed-legacy" -> f.seed(null,"[{malformed legacy",null)
        "wrong-marker" -> { f.seed();check(f.legacy.edit().putInt(MARKER,761).commit()) }
        "fresh-empty" -> {
            f.seed(null,null,null)
            val s=f.store()
            expect("fresh-empty-first-save",s.all().isEmpty() && s.save(newA))
            expect("fresh-empty-clean-marker",f.marker()=="done"&&f.shadow()==null)
        }
        else -> error("Unknown writer case")
    }
}
private fun reader(f:Fixture,tag:String,writerCode:Int) {
    expect("$tag-writer-exit",writerCode==if(tag.startsWith("crash-"))77 else 0)
    val s=f.store()
    fun blocked(view:List<Page>?) {
        val beforeTarget=f.actual();val beforeLegacy=f.shadow();val beforeMarker=f.marker()
        if(view!=null)expect("$tag-confirmed-or-blocked-view",s.all()==view)
        expect("$tag-no-further-mutation",!s.save(newB))
        expect("$tag-never-rewrites-either-backing",f.actual()==beforeTarget && f.shadow()==beforeLegacy && f.marker()==beforeMarker)
    }
    fun resumeOld(expectedMarker:String?,legacyExpected:String?) {
        expect("$tag-cold-old-view",s.all()==listOf(oldA,oldB))
        expect("$tag-cold-boundary",f.marker()==expectedMarker&&f.shadow()==legacyExpected)
        expect("$tag-resume-safe-save",s.save(newA))
        expect("$tag-resume-done",f.marker()=="done"&&f.shadow()==null&&f.snapshot(listOf(newA,oldB)))
    }
    when(tag) {
        "happy-save","happy-delete" -> {
            val exp=if(tag.endsWith("save"))listOf(newA,oldB) else listOf(oldB)
            expect("$tag-cold-expected",s.all()==exp&&f.snapshot(exp)&&f.marker()=="done"&&f.shadow()==null)
            expect("$tag-cold-prefs",f.prefsOld())
        }
        "crash-prepared-before" -> resumeOld(null,original)
        "crash-prepared-after","crash-copy-before","fail-prepared","fail-copy" -> {
            expect("$tag-cold-legacy-preserved-no-target",f.marker()=="prepared"&&f.shadow()==original&&f.actual()==null)
            blocked(emptyList())
            s.english=false;s.savePosition(b,44)
            expect("$tag-still-preserved-unrelated-write",f.shadow()==original&&f.actual()==null&&f.prefsNew())
        }
        "crash-copy-after","crash-cleanup-before","fail-cleanup" -> resumeOld("prepared",original)
        "crash-cleanup-after","crash-mutation-before","fail-cleanup-flush","fail-mutation" -> {
            resumeOld("done",null)
            if(tag.startsWith("fail-"))expect("$tag-cold-unrelated-persist",f.prefsNew())
        }
        "crash-mutation-after" -> {
            expect("$tag-cold-confirmed-user-edit",s.all()==listOf(newA,oldB)&&f.snapshot(listOf(newA,oldB)))
            expect("$tag-no-legacy-shadow",f.marker()=="done"&&f.shadow()==null)
        }
        "held-user-save" -> expect("$tag-cold-only-confirmed",s.all()==listOf(newA,oldB)&&f.marker()=="done"&&f.shadow()==null&&f.snapshot(listOf(newA,oldB)))
        "concurrent-first-migration" -> expect("$tag-cold-both-confirmed",s.all().toSet()==setOf(newA,newB)&&f.marker()=="done"&&f.shadow()==null&&f.snapshot(listOf(newA,newB)))
        "migrate-remove-both" -> expect("$tag-cold-no-resurrection",s.all().isEmpty()&&f.marker()=="done"&&f.shadow()==null&&JSONArray(f.actual()).length()==2)
        "done-missing","done-corrupt","done-wrong-type","wrong-marker" -> {
            blocked(emptyList())
            expect("$tag-preserved-stale-legacy",f.shadow()==original)
            if(tag=="done-wrong-type")expect("$tag-preserved-target-type",f.target.diskInt("saved",0)==761)
            if(tag=="wrong-marker")expect("$tag-preserved-marker-type",f.legacy.diskInt(MARKER,0)==761)
        }
        "prepared-conflict","done-downgrade","unmarked-divergent" -> {
            blocked(listOf(newA,oldB))
            expect("$tag-both-conflicting-copies-preserved",f.shadow()==original&&f.actual()==changed)
        }
        "authoritative-empty" -> {
            expect("$tag-authoritative-empty",s.all().isEmpty()&&f.marker()=="done"&&f.shadow()==null)
            expect("$tag-save-after-empty",s.save(newA)&&s.all()==listOf(newA)&&f.shadow()==null)
        }
        "malformed-legacy" -> {blocked(emptyList());expect("$tag-exact-raw-preserved",f.shadow()=="[{malformed legacy")}
        "fresh-empty" -> expect("$tag-cold-only-new",s.all()==listOf(newA)&&f.marker()=="done"&&f.shadow()==null)
        else -> error("Unknown reader")
    }
}
fun main(args:Array<String>) {
    val root=File(args[0]).apply {mkdirs()}
    val tag=args[2]
    val f=Fixture(root,tag)
    if(args[1]=="writer")writer(f,tag) else reader(f,tag,args[3].toInt())
    println("assertions=$assertions failures=$failures phase="+args[1]+" case="+tag)
    check(failures==0) { "$failures/$assertions assertions failed" }
}
