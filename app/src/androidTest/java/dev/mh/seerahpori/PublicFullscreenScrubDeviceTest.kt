package dev.mh.seerahpori

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import net.bunny.bunnystreamplayer.ui.BunnyStreamPlayer
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/** Only the public course's advertised preview; observe the SDK clock, never set it from the test. */
@RunWith(AndroidJUnit4::class)
class PublicFullscreenScrubDeviceTest {
    private val inst get()=InstrumentationRegistry.getInstrumentation()
    private fun <T> main(f:()->T):T {
        val result=java.util.concurrent.atomic.AtomicReference<Result<T>>()
        inst.runOnMainSync{ result.set(runCatching(f)) }
        return result.get().getOrThrow()
    }
    private fun <T> find(view:View,p:(View)->T?):T? {
        p(view)?.let{return it}
        if(view is ViewGroup) for(i in 0 until view.childCount) find(view.getChildAt(i),p)?.let{return it}
        return null
    }
    private fun node(n:SemanticsNode,tag:String):SemanticsNode? =
        if(n.config.getOrNull(SemanticsProperties.TestTag)==tag) n
        else n.children.firstNotNullOfOrNull{node(it,tag)}
    private fun active()=ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).singleOrNull()
    private fun root(a:Activity):Pair<View,SemanticsNode>? = find(a.window.decorView) { v->
        val screen:View=v
        (v as? RootForTest)?.let{screen to it.semanticsOwner.rootSemanticsNode}
    }
    private fun picture(a:Activity):View? {
        val id=a.resources.getIdentifier("player_view","id",a.packageName)
        return if(id==0) null else a.findViewById<View>(id)
    }
    private fun until(message:String,timeout:Long=12000,condition:()->Boolean) {
        val end=SystemClock.elapsedRealtime()+timeout
        while(SystemClock.elapsedRealtime()<end) {
            if(condition()) return
            SystemClock.sleep(120)
        }
        fail(message)
    }
    private fun touch(x0:Float,y:Float,x1:Float=x0) {
        val start=SystemClock.uptimeMillis()
        fun event(type:Int,x:Float) {
            val e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),type,x,y,0)
            try{inst.sendPointerSync(e)} finally{e.recycle()}
        }
        event(MotionEvent.ACTION_DOWN,x0)
        if(x1!=x0) for(i in 1..8){SystemClock.sleep(28);event(MotionEvent.ACTION_MOVE,x0+(x1-x0)*i/8)}
        event(MotionEvent.ACTION_UP,x1)
    }
    private fun clickTag(tag:String) {
        until("Missing classroom control: "+tag,60000){main{
            active()?.let(::root)?.let{node(it.second,tag)?.config?.getOrNull(SemanticsActions.OnClick)?.action?.invoke()}==true
        }}
    }
    private fun bounds(v:View?):Rect? = v?.let{Rect().takeIf{r->v.isShown && v.getGlobalVisibleRect(r) && !r.isEmpty}}
    /** Use the real SDK's on-screen enter/exit icon; touch the picture to reveal its chrome if hidden. */
    private fun fullscreenButton() {
        fun button():Rect? = main{
            active()?.let { a->
                val id=a.resources.getIdentifier("bunny_fullscreen","id",a.packageName)
                if(id==0) null else bounds(a.findViewById<View>(id))
            }
        }
        for(attempt in 0..3) {
            button()?.let{touch(it.exactCenterX(),it.exactCenterY());return}
            val area=main{active()?.let{a->bounds(picture(a))}}
            if(area!=null) touch(area.left+area.width()*.28f,area.top+area.height()*.27f)
            SystemClock.sleep(260)
        }
        fail("No visible fullscreen control on the provider's public player")
    }
    /** Fresh API 35 images show a system tutorial above the first immersive video. A real learner
     * taps its "Got it" button before Back reaches the app. Never acknowledge other system dialogs. */
    private fun waitForFullscreenInput() {
        until("Fullscreen must own input after the first-use Android tutorial",7000) {
            if(main { active()?.hasWindowFocus()==true }) true else {
                val root=inst.uiAutomation.rootInActiveWindow
                val pkg=root?.packageName?.toString()
                if(root!=null && (pkg=="android" || pkg=="com.android.systemui")) {
                    fun nodes(n:AccessibilityNodeInfo):List<AccessibilityNodeInfo> =
                        listOf(n)+(0 until n.childCount).flatMap{i->n.getChild(i)?.let(::nodes).orEmpty()}
                    val all=nodes(root)
                    val coach=all.any{n->
                        val s=n.text?.toString().orEmpty().lowercase()
                        "full screen" in s || "fullscreen" in s || ("exit" in s && "swipe" in s)
                    }
                    if(coach) all.firstOrNull{ it.isEnabled && it.text?.toString().equals("Got it",true) }?.let { button->
                        // Android-owned tutorial: use its advertised click action, not app-window input injection.
                        if(button.isClickable) button.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    }
                }
                false
            }
        }
    }
    @Test fun scrubPausedAndPlayingAcrossFullscreenThenReturnToSameClass() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("publicPreview")=="yes")
        val ctx=inst.targetContext
        assertTrue(ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE).getBoolean("upgradeTest",false))
        val store=StudyStore(ctx)
        val course=courses.first()
        val lesson=course.preview(course.samples[1])
        val neighbour=course.preview(course.samples.first())
        val prefs=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        val hadMarker=prefs.contains("seconds:$lesson")
        val priorMarker=store.position(lesson)
        val otherBefore=store.position(neighbour)
        val intent=Intent(ctx,ClassroomActivity::class.java).putExtra(ClassroomActivity.URL,lesson)
        val scenario=ActivityScenario.launch<ClassroomActivity>(intent)
        try {
            val home=main{active() as ClassroomActivity}
            val original=main{home.resources.configuration.orientation}
            var viewDetached=0
            clickTag("start-android-video")
            var player:BunnyStreamPlayer?=null
            until("Public video never advanced",60000){main{
                player=find(home.window.decorView){it as? BunnyStreamPlayer}
                player?.let{it.isPlaying() && it.getCurrentPosition()>2200 && it.getDuration()>30000}==true
            }}
            val engine=player!!
            main {engine.addOnAttachStateChangeListener(object:View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v:View){}
                override fun onViewDetachedFromWindow(v:View){viewDetached++}
            })}
            fun at()=main{engine.getCurrentPosition()}
            fun playing()=main{engine.isPlaying()}
            val duration=main{engine.getDuration()}
            fun landscapePicture()=main{
                val a=active()
                if(a==null) false else {
                    val area=bounds(picture(a))
                    a.resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE &&
                        area!=null && area.width()>=a.window.decorView.width*.85f && area.height()>=a.window.decorView.height*.75f
                }
            }
            fun returned()=main{
                active()===home && home.resources.configuration.orientation==original && home.intent.getStringExtra(ClassroomActivity.URL)==lesson &&
                    find(home.window.decorView){it as? BunnyStreamPlayer}===engine && root(home)?.second?.let{node(it,"seek")}!=null
            }
            fun diagnosis():String {
                val focusPkg=inst.uiAutomation.rootInActiveWindow?.packageName?.toString()
                return main {
                    val a=active()
                    "active="+a?.javaClass?.simpleName+", focus package="+focusPkg+
                    ", app focused="+a?.hasWindowFocus()+", original orientation="+original+
                    ", current orientation="+a?.resources?.configuration?.orientation+
                    ", classroom restored="+(a===home)+", same decoder="+(find(home.window.decorView){it as? BunnyStreamPlayer}===engine)+
                    ", timeline="+(root(home)?.second?.let{node(it,"seek")}!=null)+", clock="+engine.getCurrentPosition()+
                    "ms, duration="+engine.getDuration()+"ms, playing="+engine.isPlaying()
                }
            }
            fun evidence(label:String) {inst.sendStatus(2,Bundle().apply {putString("stream","\n"+label+": "+diagnosis()+"\n")})}
            clickTag("play-pause")
            until("Could not pause"){!playing()}
            val slider=main{
                val (view,tree)=requireNotNull(root(home))
                val b=requireNotNull(node(tree,"seek")).boundsInRoot
                val xy=IntArray(2);view.getLocationOnScreen(xy)
                floatArrayOf(xy[0]+b.left,xy[1]+(b.top+b.bottom)/2,b.width)
            }
            assertTrue("Seek track is too narrow to use",slider[2]>40f)
            // Physical touch, not an SDK seek. The exact conversion depends on thumb/padding size.
            touch(slider[0]+slider[2]*.10f,slider[1],slider[0]+slider[2]*.38f)
            try {
                until("A scrub on the actual slider must move the real paused clock"){
                    !playing() && at() in (duration*.19).toLong()..(duration*.57).toLong()
                }
            } catch(e:AssertionError) {
                throw AssertionError("Physical scrub: position="+at()+"ms, duration="+duration+"ms, playing="+playing()+
                    ", visible track x/y/width="+slider.joinToString(),e)
            }
            val scrubbed=at()
            evidence("Paused after physical scrub")
            fullscreenButton()
            until("Paused fullscreen must fill the landscape screen"){landscapePicture()}
            SystemClock.sleep(1300)
            assertFalse("Paused scrub must not start in fullscreen",playing())
            assertTrue("Paused fullscreen changes position",abs(at()-scrubbed)<=550)
            waitForFullscreenInput()
            evidence("Paused in landscape before Android Back")
            inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            try {until("Back must restore the same course, lesson, scrubber and orientation"){returned()}}
            catch(e:AssertionError){throw AssertionError("Android Back: "+diagnosis(),e)}
            SystemClock.sleep(1100)
            assertFalse("Leaving paused fullscreen restarted the video",playing())
            assertTrue("Paused round trip moved the playhead",abs(at()-scrubbed)<=550)
            clickTag("play-pause")
            try {until("Explicit Play must advance the real stream"){playing() && at()>scrubbed+1100}}
            catch(e:AssertionError){throw AssertionError("Play after returning inline: "+diagnosis(),e)}
            val entering=at()
            fullscreenButton()
            until("Playing fullscreen must fill the landscape screen"){landscapePicture()}
            until("Entering fullscreen from Play must keep playback advancing",7000){playing() && at()>entering+1100}
            waitForFullscreenInput()
            val beforeReturn=at()
            fullscreenButton()
            until("Exit icon must return to the same classroom and earlier orientation"){returned()}
            until("Returning inline from Play must keep playback advancing",7000){playing() && at()>beforeReturn+1100}
            assertTrue("Mode toggle must not jump to another part of the lesson",at() in scrubbed..(scrubbed+33000))
            clickTag("play-pause")
            until("Final pause must settle"){!playing()}
            val stopped=at()
            assertEquals("Fullscreen must not detach and stop the classroom decoder",0,main{viewDetached})
            scenario.recreate()
            until("Restoring the activity must offer Play without starting the SDK",60000){main{
                active()?.let{a->root(a)?.second?.let{node(it,"start-android-video")}!=null &&
                    find(a.window.decorView){it as? BunnyStreamPlayer}==null}==true
            }}
            assertTrue("Saved resume point belongs to the same public lesson",abs(store.position(lesson)-stopped/1000)<=1)
            assertEquals("Neighbouring lesson's marker must not change",otherBefore,store.position(neighbour))
            inst.sendStatus(1,Bundle().apply{putString("stream","\nPublic classroom SDK clock (ms): duration=$duration, paused scrub=$scrubbed, before fullscreen exit=$beforeReturn, restored bookmark="+store.position(lesson)+"s\n")})
        } finally {
            try { scenario.close() } finally {
                // Test fixture only: leave this preview marker exactly as the next independent
                // instrumentation invocation found it. Never clear the shelf or another lesson.
                if(hadMarker) store.savePosition(lesson,priorMarker)
                else prefs.edit().remove("seconds:$lesson").commit()
            }
        }
    }
}
