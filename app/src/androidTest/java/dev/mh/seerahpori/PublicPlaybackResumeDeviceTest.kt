package dev.mh.seerahpori

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.bunny.bunnystreamplayer.ui.BunnyStreamPlayer
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/** Exercises the public classroom's normal buttons and observes the real SDK clock, not a saved value. */
@RunWith(AndroidJUnit4::class)
class PublicPlaybackResumeDeviceTest {
    private fun <T> findView(view:View,match:(View)->T?):T? {
        match(view)?.let{return it}
        if(view is ViewGroup) for(i in 0 until view.childCount) findView(view.getChildAt(i),match)?.let{return it}
        return null
    }
    private fun choose(n:SemanticsNode,predicate:(SemanticsNode)->Boolean):SemanticsNode? {
        if(predicate(n)) return n
        return n.children.firstNotNullOfOrNull { choose(it,predicate) }
    }
    private fun until(label:String,ms:Long=60000,f:()->Boolean) {
        val end=SystemClock.elapsedRealtime()+ms
        while(SystemClock.elapsedRealtime()<end) {
            if(f()) return
            SystemClock.sleep(140)
        }
        fail("Timed out: "+label)
    }
    @Test fun seekBackgroundRecreateLeaveAndResumeOnlyOnRequest() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("publicPreview")=="yes")
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        assertTrue(ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE).getBoolean("upgradeTest",false))
        val store=StudyStore(ctx)
        val course=courses.first()
        val lesson=course.preview(course.samples[1])
        val neighbour=course.preview(course.samples.first())
        val neighbourBefore=store.position(neighbour)
        fun launch()=ActivityScenario.launch<ClassroomActivity>(
            Intent(ctx,ClassroomActivity::class.java).putExtra(ClassroomActivity.URL,lesson))
        var scenario=launch()
        fun node(tag:String?=null,label:String?=null,tap:Boolean=false):Boolean {
            var ok=false
            scenario.onActivity { a ->
                val root=findView(a.window.decorView){ (it as? RootForTest)?.semanticsOwner?.rootSemanticsNode } ?: return@onActivity
                val n=choose(root){ candidate ->
                    val c=candidate.config
                    val match=if(tag!=null) c.getOrNull(SemanticsProperties.TestTag)==tag
                        else c.getOrNull(SemanticsProperties.Text)?.any{it.text.startsWith(label!!)}==true
                    match && (!tap || c.getOrNull(SemanticsActions.OnClick)!=null)
                }
                ok=if(tap) n?.config?.getOrNull(SemanticsActions.OnClick)?.action?.invoke()==true else n!=null
            }
            return ok
        }
        data class Clock(val at:Long,val duration:Long,val playing:Boolean)
        fun clock():Clock? {
            var c:Clock?=null
            scenario.onActivity { a ->
                val v=findView(a.window.decorView){it as? BunnyStreamPlayer}
                if(v!=null) c=Clock(v.getCurrentPosition(),v.getDuration(),v.isPlaying())
            }
            return c
        }
        fun idle() {
            until("public native idle controls"){node(tag="start-android-video")}
            assertNull("No SDK player before an explicit tap",clock())
        }
        fun tap(tag:String?=null,label:String?=null) = until("classroom action "+(tag?:label)) {node(tag,label,true)}
        try {
            idle()
            tap(tag="start-android-video")
            until("actual public video advanced"){clock()?.let{it.playing && it.duration>30000 && it.at>2500}==true}
            until("playing transport is visible"){node(label="Pause")}
            tap(tag="play-pause")
            until("native pause"){clock()?.playing==false}
            until("paused transport is visible"){node(label=" Play")}
            val before=clock()!!.at
            repeat(2){tap(label="+10 s")}
            until("both seeks reached the real stream"){ (clock()?.at?:0L)>=before+17000 }
            tap(tag="play-pause")
            until("explicit restart before background"){clock()?.playing==true}
            scenario.moveToState(Lifecycle.State.STARTED)
            until("background must pause native playback",2500){clock()?.playing==false}
            val stopped=clock()!!.at
            SystemClock.sleep(1800)
            assertTrue("No hidden playback",abs(clock()!!.at-stopped)<=550)
            val bookmark=store.position(lesson)
            assertTrue("Bookmark must reflect the SDK clock, not an older UI tick",abs(bookmark-stopped/1000)<=1)
            scenario.moveToState(Lifecycle.State.RESUMED)
            SystemClock.sleep(1400)
            assertFalse("Foreground must not resume without a tap",clock()!!.playing)
            scenario.recreate()
            idle()
            assertTrue("Recreated screen offers exact persisted position",node(label="Resume at "+dev.mh.seerahpori.clock(bookmark)))
            scenario.close()
            scenario=launch()
            idle()
            SystemClock.sleep(1000)
            assertNull(clock())
            tap(label="Resume at "+dev.mh.seerahpori.clock(bookmark))
            until("resumed stream actually plays near saved position") {
                clock()?.let{it.playing && it.at>=bookmark*1000L-1500 && it.at<bookmark*1000L+5000}==true
            }
            val resumed=clock()!!.at
            until("resumed content advances"){(clock()?.at?:0L)>resumed+1200}
            until("resumed transport is visible"){node(label="Pause")}
            tap(tag="play-pause")
            until("paused for rewind"){clock()?.playing==false}
            while((clock()?.at?:0)>400L) {
                val old=clock()!!.at
                tap(label="−10 s")
                until("backward transport changes position",3500){(clock()?.at?:old)<old}
            }
            scenario.close()
            scenario=launch()
            idle()
            assertEquals("Rewinding to start must clear the old Resume marker",0,store.position(lesson))
            assertFalse(node(label="Resume at "))
            assertEquals("Another public lesson must keep its original bookmark",neighbourBefore,store.position(neighbour))
        } finally {scenario.close()}
    }
}
