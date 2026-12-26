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

    /** Android's own Home/Overview UI. Do not move ActivityScenario's state or start a new lesson
     * on return: neither exercises the user's existing task after the Activity has really stopped. */
    private fun systemInput(command:String) {
        android.os.ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
    }

    private fun returnFromOverview(label:String,launcher:String) {
        fun nodes(n:AccessibilityNodeInfo):List<AccessibilityNodeInfo> =
            listOf(n)+(0 until n.childCount).flatMap{i->n.getChild(i)?.let(::nodes).orEmpty()}
        fun caption(n:AccessibilityNodeInfo):String =
            listOfNotNull(n.text?.toString(),n.contentDescription?.toString()).joinToString(" ")
        var seen=""
        for(attempt in 1..2) {
            if(attempt==2) {
                // Only repeat system navigation: never substitute an unlabelled coordinate or relaunch the activity.
                if(inst.uiAutomation.rootInActiveWindow?.packageName?.toString()!=launcher)
                    fail("Overview lost the launcher: "+seen)
                systemInput("input keyevent KEYCODE_HOME")
                inst.sendStatus(2,Bundle().apply{putString("stream","\nReopening system Overview: the labelled task was not exposed on the first pass.\n")})
            }
            try { inst.uiAutomation.waitForIdle(300,2500) } catch(_:java.util.concurrent.TimeoutException) { /* inspect the actual window below */ }
            systemInput("input keyevent KEYCODE_APP_SWITCH")
            try {
                until("No labelled Seerahpori task in Android Overview",9000) {
                    if(android.os.Build.VERSION.SDK_INT>=33) inst.uiAutomation.clearCache()
                    val r=inst.uiAutomation.rootInActiveWindow ?: return@until false
                    val pkg=r.packageName?.toString()
                    if(pkg!=launcher && pkg!="com.android.systemui") return@until false
                    val all=nodes(r)
                    val screen=Rect().also{r.getBoundsInScreen(it)}
                    fun box(n:AccessibilityNodeInfo)=Rect().also{n.getBoundsInScreen(it)}
                    val labelled=all.filter{it.isVisibleToUser && caption(it).contains(label,true)}
                    seen="launcher="+pkg+", labelled="+labelled.map{(it.viewIdResourceName?:it.className).toString()+":"+box(it)}+
                        ", visible controls="+all.filter{it.isVisibleToUser}.mapNotNull{it.viewIdResourceName?.substringAfterLast('/')}.distinct().take(25)
                    // The card, not a tiny context-menu/app icon. Restrict the destination to a
                    // genuinely labelled card or its task-thumbnail ancestor in the system overview.
                    val target=labelled.asSequence().flatMap { n->
                        generateSequence(n){it.parent}.take(4)
                    }.firstOrNull { n->
                        val b=box(n)
                        n.isVisibleToUser && b.width()>screen.width()*.25f && b.height()>screen.height()*.25f &&
                            b.width()*b.height()<screen.width()*screen.height()*.95f &&
                            (caption(n).contains(label,true) ||
                                n.viewIdResourceName.orEmpty().substringAfterLast('/') in setOf("task_view","snapshot") ||
                                n.className.toString().endsWith("TaskView"))
                    } ?: return@until false
                    val b=box(target)
                    systemInput("input tap "+b.centerX()+" "+b.centerY())
                    true
                }
                return
            } catch(e:AssertionError) { if(attempt==2) throw AssertionError("Overview: "+seen,e) }
        }
    }

    @Test fun homeAndOverviewReturnToTheSamePausedFullscreenLesson() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("publicPreview")=="yes")
        val ctx=inst.targetContext
        val prefs=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        assertTrue(prefs.getBoolean("upgradeTest",false))
        val store=StudyStore(ctx)
        val course=courses.first()
        val lesson=course.preview(course.samples[1])
        val neighbour=course.preview(course.samples.first())
        val neighbourBefore=store.position(neighbour)
        val hadMarker=prefs.contains("seconds:$lesson")
        val priorMarker=store.position(lesson)
        val label=ctx.packageManager.getApplicationLabel(ctx.applicationInfo).toString()
        val homeIntent=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launcher=android.os.ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand(
            "cmd package resolve-activity --brief -a "+homeIntent.action+" -c "+Intent.CATEGORY_HOME
        )).bufferedReader().use{it.readLines().lastOrNull{line->"/" in line}?.trim()?.substringBefore('/')}
        assertFalse("No Android Home activity resolved",launcher.isNullOrBlank())
        val scenario=ActivityScenario.launch<ClassroomActivity>(Intent(ctx,ClassroomActivity::class.java).putExtra(ClassroomActivity.URL,lesson))
        try {
            val classroom=main{active() as ClassroomActivity}
            val original=main{classroom.resources.configuration.orientation}
            val task=main{classroom.taskId}
            clickTag("start-android-video")
            var player:BunnyStreamPlayer?=null
            until("Official public video did not advance",60000){main{
                player=find(classroom.window.decorView){it as? BunnyStreamPlayer}
                player?.let{it.isPlaying() && it.getCurrentPosition()>5000 && it.getDuration()>30000}==true
            }}
            val engine=player!!
            fun at()=main{engine.getCurrentPosition()}
            fun playing()=main{engine.isPlaying()}
            fun stage()=main{ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(classroom)}
            fun same()=active()===classroom && classroom.taskId==task && classroom.intent.getStringExtra(ClassroomActivity.URL)==lesson &&
                find(classroom.window.decorView){it as? BunnyStreamPlayer}===engine
            fun fullscreen()=main{
                val b=bounds(picture(classroom))
                same() && original!=Configuration.ORIENTATION_LANDSCAPE &&
                    classroom.resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE &&
                    b!=null && b.width()>=classroom.window.decorView.width*.85f && b.height()>=classroom.window.decorView.height*.75f
            }
            fun still(label:String,start:Long) {
                // Sample across more than one poll/checkpoint; a single transient paused observation is not enough.
                repeat(9) {
                    val state=main{engine.isPlaying() to engine.getCurrentPosition()}
                    assertFalse(label+" unexpectedly played at "+state.second+"ms",state.first)
                    assertTrue(label+" moved: "+start+" to "+state.second+"ms",abs(state.second-start)<=350)
                    SystemClock.sleep(200)
                }
            }
            fun journey(wasPlaying:Boolean) {
                assertEquals("Incorrect precondition before entering fullscreen",wasPlaying,playing())
                fullscreenButton()
                until("Video did not fill the native landscape screen"){fullscreen()}
                waitForFullscreenInput()
                val entering=at()
                if(wasPlaying) until("Video stalled before Home"){playing() && at()>entering+750}
                else still("Paused before Home",entering)
                val before=at()
                systemInput("input keyevent KEYCODE_HOME")
                until("Home must actually stop the classroom and give focus to the launcher",9000) {
                    stage()==Stage.STOPPED && inst.uiAutomation.rootInActiveWindow?.packageName?.toString()==launcher
                }
                assertFalse("Playing audio on the launcher",playing())
                val stopped=at()
                assertTrue("Position jumped while entering Home: "+before+" to "+stopped,
                    stopped>=before-350 && stopped<=before+(if(wasPlaying) 4500 else 350))
                still("Hidden at Home",stopped)
                val saved=store.position(lesson)
                assertTrue("Bookmark after Home is "+saved+"s, decoder is "+stopped+"ms",abs(saved-stopped/1000)<=1)
                returnFromOverview(label,launcher!!)
                until("Overview must return the existing classroom, same lesson, task, decoder and landscape surface"){fullscreen()}
                waitForFullscreenInput()
                val foreground=at()
                still("Re-entered fullscreen without a Play tap",stopped)
                inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                until("Back must exit only fullscreen and restore this same inline classroom and orientation"){main{
                    same() && classroom.resources.configuration.orientation==original && root(classroom)?.second?.let{node(it,"seek")}!=null
                }}
                still("Inline after Back",stopped)
                assertEquals("Neighbouring public lesson was touched",neighbourBefore,store.position(neighbour))
                inst.sendStatus(2,Bundle().apply{putString("stream","\nFullscreen Home/Overview: playingBefore="+wasPlaying+
                    ", before="+before+"ms, stopped="+stopped+"ms, restored="+foreground+"ms, inline="+at()+"ms, bookmark="+saved+"s\n")})
            }
            journey(true)
            journey(false)
            val paused=at()
            clickTag("play-pause")
            until("Explicit Play after both Home trips must advance the same decoder"){playing() && at()>paused+1200}
            inst.sendStatus(2,Bundle().apply{putString("stream","\nExplicit Play: "+paused+" to "+at()+"ms\n")})
        } finally {
            try { scenario.close() } finally {
                if(hadMarker) store.savePosition(lesson,priorMarker) else prefs.edit().remove("seconds:$lesson").commit()
            }
        }
    }

    /** Exercise the classroom's own visible rate button; reading the provider clock/rate is the
     * oracle. The test never sets a rate, asks for a stream URL or changes a real account. */
    @Test fun learnerCanReachEveryOfferedSpeedIncludingSlowPlayback() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("publicPreview")=="yes")
        val ctx=inst.targetContext
        val prefs=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        assertTrue(prefs.getBoolean("upgradeTest",false))
        val store=StudyStore(ctx)
        val course=courses.first()
        val lesson=course.preview(course.samples[1])
        val hadMarker=prefs.contains("seconds:$lesson")
        val priorMarker=store.position(lesson)
        val scenario=ActivityScenario.launch<ClassroomActivity>(Intent(ctx,ClassroomActivity::class.java).putExtra(ClassroomActivity.URL,lesson))
        try {
            val classroom=main{active() as ClassroomActivity}
            clickTag("start-android-video")
            var player:BunnyStreamPlayer?=null
            until("Public playback not ready for speed selection",60000){main{
                player=find(classroom.window.decorView){it as? BunnyStreamPlayer}
                player?.let{it.isPlaying() && it.getCurrentPosition()>2000 && it.getDuration()>30000}==true
            }}
            val engine=player!!
            fun rate()=main{engine.playbackSpeed}
            fun at()=main{engine.getCurrentPosition()}
            fun playing()=main{engine.isPlaying()}
            val offered=main{engine.getPlaybackSpeeds().distinct().sorted()}
            val initial=rate()
            fun log(s:String)=inst.sendStatus(2,Bundle().apply{putString("stream","\n"+s+"\n")})
            log("Public SDK rates="+offered+", initial="+initial)
            assertTrue("The selected public preview must offer slower and faster choices",offered.any{it<1f} && 1f in offered && offered.any{it>=2f})
            assertTrue("Initial rate not in this lesson's offered list",initial in offered)
            fun button(n:SemanticsNode,wanted:String):SemanticsNode? =
                if(n.config.getOrNull(SemanticsProperties.Text)?.any{it.text==wanted}==true &&
                    n.config.getOrNull(SemanticsActions.OnClick)!=null) n
                else n.children.firstNotNullOfOrNull{button(it,wanted)}
            fun chooseSpeed(current:Float) {
                val label=current.toString().removeSuffix(".0")+"×"
                var xy:Pair<Float,Float>?=null
                until("No visible learner speed button at "+label){main{
                    val (v,tree)=root(classroom) ?: return@main false
                    val target=button(tree,label) ?: return@main false
                    val b=target.boundsInRoot
                    if(b.width<24*v.resources.displayMetrics.density || b.height<16*v.resources.displayMetrics.density) {
                        // Reveal the same horizontally scrollable transport used on narrow phones.
                        generateSequence(target.parent){it.parent}.firstOrNull{
                            it.config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)!=null
                        }?.config?.getOrNull(SemanticsActions.ScrollBy)?.action?.invoke(500f,0f)
                        false
                    } else {
                        val pos=IntArray(2);v.getLocationOnScreen(pos)
                        xy=Pair(pos[0]+(b.left+b.right)/2,pos[1]+(b.top+b.bottom)/2)
                        true
                    }
                }}
                val (x,y)=requireNotNull(xy)
                touch(x,y)
                until("Physical speed-button tap did not change the decoder from "+label){abs(rate()-current)>.01f}
            }
            clickTag("play-pause")
            until("Could not pause before comparing speed choices"){!playing()}
            val paused=at()
            val visited=mutableListOf(initial)
            repeat(offered.size) {
                chooseSpeed(rate())
                val next=rate()
                visited.add(next)
                assertTrue("Not a provider-offered rate: "+next,next in offered)
                assertFalse("Changing speed must not unpause the lesson",playing())
                assertTrue("Changing speed must not seek",abs(at()-paused)<=350)
            }
            log("Public classroom rate cycle="+visited)
            assertEquals("Classroom shortcut cannot reach every speed offered by this lesson: "+visited,offered.toSet(),visited.toSet())
            assertEquals("One complete cycle must return to its initial rate",initial,rate(),.01f)
            fun select(target:Float) {
                repeat(offered.size) { if(abs(rate()-target)<.01f) return; chooseSpeed(rate()) }
                assertEquals(target,rate(),.01f)
            }
            fun measure(target:Float) {
                select(target)
                clickTag("play-pause")
                until("Explicit Play at "+target+" did not start"){playing()}
                var media=0L
                var elapsed=0L
                var observed=0.0
                // A startup rebuffer isn't a speed measurement. Require an uninterrupted interval.
                var matched=false
                for(attempt in 0..2) {
                    val start=at()
                    val now=SystemClock.elapsedRealtime()
                    var uninterrupted=true
                    repeat(10) { SystemClock.sleep(200);if(!playing()) uninterrupted=false }
                    media=at()-start
                    elapsed=SystemClock.elapsedRealtime()-now
                    observed=media.toDouble()/elapsed.coerceAtLeast(1)
                    if(uninterrupted && abs(observed-target)<target*.22){matched=true;break}
                }
                assertTrue("Decoder clock at "+target+"×: "+media+"ms in "+elapsed+"ms",matched)
                log("Public clock at "+target+"×: "+media+"ms in "+elapsed+"ms ("+observed+"×)")
                clickTag("play-pause")
                until("Pause after clock measurement"){!playing()}
            }
            measure(offered.first())
            measure(offered.first { it>=2f })
            select(initial)
        } finally {
            try { scenario.close() } finally {
                if(hadMarker) store.savePosition(lesson,priorMarker) else prefs.edit().remove("seconds:$lesson").commit()
            }
        }
    }

    /** Actual provider PiP tap and Android's own pinned-window actions. Do not invoke enterPiP,
     * move ActivityScenario, or set the player's position/play state from the test. */
    @Test fun explicitPictureInPictureKeepsOnlyTheSameLessonAndStopsOnClose() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("publicPreview")=="yes")
        val ctx=inst.targetContext
        assertTrue("API 35 test image must support PiP",
            ctx.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE))
        val prefs=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        assertTrue(prefs.getBoolean("upgradeTest",false))
        val store=StudyStore(ctx)
        val course=courses.first()
        val lesson=course.preview(course.samples[1])
        val neighbour=course.preview(course.samples.first())
        val neighbourBefore=store.position(neighbour)
        val hadMarker=prefs.contains("seconds:$lesson")
        val priorMarker=store.position(lesson)
        val automation=inst.uiAutomation
        val oldFlags=automation.serviceInfo.flags
        automation.serviceInfo=automation.serviceInfo.apply {
            flags=flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        }
        val scenario=ActivityScenario.launch<ClassroomActivity>(Intent(ctx,ClassroomActivity::class.java).putExtra(ClassroomActivity.URL,lesson))
        try {
            val classroom=main{active() as ClassroomActivity}
            val task=main{classroom.taskId}
            clickTag("start-android-video")
            var player:BunnyStreamPlayer?=null
            until("The actual public lesson did not start",60000){main{
                player=find(classroom.window.decorView){it as? BunnyStreamPlayer}
                player?.let{it.isPlaying() && it.getCurrentPosition()>5200 && it.getDuration()>30000}==true
            }}
            val engine=player!!
            fun at()=main{engine.getCurrentPosition()}
            fun playing()=main{engine.isPlaying()}
            fun inPip()=main{classroom.isInPictureInPictureMode}
            fun same()=classroom.taskId==task && classroom.intent.getStringExtra(ClassroomActivity.URL)==lesson &&
                find(classroom.window.decorView){it as? BunnyStreamPlayer}===engine
            fun log(s:String)=inst.sendStatus(2,Bundle().apply{putString("stream","\n"+s+"\n")})
            fun enterByTap() {
                assertFalse("Already in PiP before explicit tap",inPip())
                fun icon()=main{
                    val id=classroom.resources.getIdentifier("bunny_pip","id",classroom.packageName)
                    if(id==0) null else bounds(classroom.findViewById<View>(id))
                }
                var iconBox=icon()
                if(iconBox==null) {
                    val b=main{bounds(picture(classroom))} ?: error("No visible public lesson")
                    touch(b.left+b.width()*.28f,b.top+b.height()*.27f)
                    until("Provider PiP control not visible on this public lesson",4000){iconBox=icon();iconBox!=null}
                }
                val b=requireNotNull(iconBox)
                touch(b.exactCenterX(),b.exactCenterY())
                until("Tapping the visible provider PiP button did not pin the classroom",9000){inPip()}
                until("Pinned window must show only the same decoder, not the curriculum or transport",9000){main{
                    val decor=classroom.window.decorView
                    val pic=picture(classroom)
                    val tree=root(classroom)?.second
                    same() && tree!=null && node(tree,"next")==null && node(tree,"seek")==null &&
                        pic!=null && pic.width>=decor.width*.94 && pic.height>=decor.height*.94
                }}
            }
            fun systemPip(action:Int,id:String) {
                // Android's own accessibility connection offers EXPAND and DISMISS. The visible
                // SystemUI menu is the normal fallback; neither path launches a new classroom.
                fun pinned()=automation.windows.singleOrNull{it.isInPictureInPictureMode}
                fun nodes(n:AccessibilityNodeInfo):List<AccessibilityNodeInfo> =
                    listOf(n)+(0 until n.childCount).flatMap{i->n.getChild(i)?.let(::nodes).orEmpty()}
                var acted=false
                var revealed=false
                var seen=""
                until("Android did not expose its PiP "+id+" action",8000) {
                    if(android.os.Build.VERSION.SDK_INT>=33) automation.clearCache()
                    val win=pinned()
                    val r=win?.root
                    val options=r?.actionList.orEmpty().map{it.id}
                    if(action in options && r?.performAction(action)==true) acted=true
                    if(!acted) {
                        val buttons=automation.windows.mapNotNull{it.root}
                            .filter{it.packageName?.toString()=="com.android.systemui"}.flatMap(::nodes)
                        val btn=buttons.firstOrNull{it.isVisibleToUser && it.isEnabled &&
                            it.viewIdResourceName.orEmpty().substringAfterLast('/')==id}
                        seen="pinned="+(win!=null)+", root actions="+options+", controls="+buttons.mapNotNull{it.viewIdResourceName?.substringAfterLast('/')}.distinct().take(20)
                        if(btn!=null) {
                            val box=Rect().also{btn.getBoundsInScreen(it)}
                            if(!box.isEmpty) {systemInput("input tap "+box.centerX()+" "+box.centerY());acted=true}
                        } else if(!revealed && win!=null) {
                            val box=Rect().also{win.getBoundsInScreen(it)}
                            if(!box.isEmpty) {
                                systemInput("input tap "+box.centerX()+" "+box.centerY());revealed=true
                            }
                        }
                    }
                    acted
                }
                log("System PiP "+id+" accepted; "+seen)
            }
            fun inline() {
                systemPip(AccessibilityNodeInfo.ACTION_EXPAND,"expand_button")
                until("Expanding PiP must return to the existing inline lesson",10000){main{
                    !classroom.isInPictureInPictureMode && active()===classroom && same() &&
                        root(classroom)?.second?.let{node(it,"seek")!=null && node(it,"next")!=null}==true
                }}
            }
            val before=at()
            enterByTap()
            until("A playing public lesson stopped in PiP"){playing() && at()>before+1700}
            val floating=at()
            inline()
            until("Expanding a playing window stopped playback"){playing() && at()>floating+800}
            log("Playing PiP clock: "+before+"ms → "+floating+"ms → inline "+at()+"ms")
            clickTag("play-pause")
            until("Explicit pause did not settle"){!playing()}
            val paused=at()
            enterByTap()
            repeat(8) {
                assertFalse("PiP unpaused a deliberately paused lesson",playing())
                assertTrue("Paused PiP moved the clock: "+paused+" to "+at(),abs(at()-paused)<=350)
                SystemClock.sleep(200)
            }
            inline()
            assertFalse("Expanding a paused PiP restarted the lesson",playing())
            assertTrue("Expanded paused window lost position",abs(at()-paused)<=350)
            log("Paused PiP round trip: "+paused+"ms → "+at()+"ms")
            clickTag("play-pause")
            until("Explicit play not resumed"){playing()}
            enterByTap()
            val entry=at()
            until("No sustained playback before closing PiP"){playing() && at()>entry+5200}
            val closing=at()
            systemPip(AccessibilityNodeInfo.ACTION_DISMISS,"dismiss")
            until("Closing the floating window must stop real playback",10000){main{
                val stage=ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(classroom)
                (stage==Stage.STOPPED || stage==Stage.DESTROYED) && !engine.isPlaying()
            }}
            val finalBookmark=store.position(lesson)
            assertTrue("Closed PiP saved "+finalBookmark+"s, not the closing clock "+closing+"ms",
                finalBookmark>=closing/1000-1 && finalBookmark<=closing/1000+5)
            assertEquals("Closing PiP touched a different lesson",neighbourBefore,store.position(neighbour))
            log("Dismissed playing PiP: entry="+entry+"ms, closing="+closing+"ms, saved="+finalBookmark+"s")
        } finally {
            try{scenario.close()} finally {
                automation.serviceInfo=automation.serviceInfo.apply{flags=oldFlags}
                if(hadMarker) store.savePosition(lesson,priorMarker) else prefs.edit().remove("seconds:$lesson").commit()
            }
        }
    }

    /** Capability evidence for one advertised free preview. Read Media3 state only: all quality
     * changes go through the SDK's visible learner menu, never a track selector or an SDK setter. */
    @Test fun chooseManualQualityAndRestoreAutoOnThePlayingPublicLesson() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("publicPreview")=="yes")
        val ctx=inst.targetContext
        val prefs=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        assertTrue(prefs.getBoolean("upgradeTest",false))
        val store=StudyStore(ctx)
        val course=courses.first()
        val lesson=course.preview(course.samples[1])
        val neighbour=course.preview(course.samples.first())
        val neighbourBefore=store.position(neighbour)
        val hadMarker=prefs.contains("seconds:$lesson")
        val priorMarker=store.position(lesson)
        val scenario=ActivityScenario.launch<ClassroomActivity>(Intent(ctx,ClassroomActivity::class.java).putExtra(ClassroomActivity.URL,lesson))
        try {
            val classroom=main{active() as ClassroomActivity}
            val task=main{classroom.taskId}
            clickTag("start-android-video")
            var player:BunnyStreamPlayer?=null
            until("Public preview did not start",60000){main{
                player=find(classroom.window.decorView){it as? BunnyStreamPlayer}
                player?.let{it.isPlaying() && it.getCurrentPosition()>2000 && it.getDuration()>30000}==true
            }}
            val engine=requireNotNull(player)
            val surface=main{picture(classroom) as androidx.media3.ui.PlayerView}
            val decoder=main{requireNotNull(surface.player) as androidx.media3.exoplayer.ExoPlayer}
            data class Sample(val w:Int,val h:Int,val maxW:Int,val maxH:Int,val position:Long,val playing:Boolean,
                val bufferedTo:Long,val input:String,val selected:String,val frames:Int)
            fun sample()=main{
                assertSame("Player view no longer attached to this lesson",engine,find(classroom.window.decorView){it as? BunnyStreamPlayer})
                assertSame("SDK switched away from the original decoder",decoder,surface.player)
                val size=decoder.videoSize
                val cap=decoder.trackSelectionParameters
                val input=decoder.videoFormat
                val renditions=decoder.currentTracks.groups.filter{it.type==androidx.media3.common.C.TRACK_TYPE_VIDEO}
                    .flatMap{group->(0 until group.length).filter{group.isTrackSelected(it)}.map{group.getTrackFormat(it)}}
                    .map{it.width.toString()+"x"+it.height}.distinct().joinToString("/")
                val counters=decoder.videoDecoderCounters
                counters?.ensureUpdated()
                Sample(size.width,size.height,cap.maxVideoWidth,cap.maxVideoHeight,decoder.currentPosition,decoder.isPlaying,
                    decoder.bufferedPosition,input?.let{it.width.toString()+"x"+it.height}.orEmpty(),renditions,counters?.renderedOutputBufferCount?:0)
            }
            fun log(s:String)=inst.sendStatus(2,Bundle().apply{putString("stream","\nPublic quality: "+s+"\n")})
            fun icon()=main {
                val id=classroom.resources.getIdentifier("bunny_settings","id",classroom.packageName)
                if(id==0) null else bounds(classroom.findViewById<View>(id))
            }
            fun popupText():List<Pair<String,Rect>> {
                if(android.os.Build.VERSION.SDK_INT>=33) inst.uiAutomation.clearCache()
                val r=inst.uiAutomation.rootInActiveWindow ?: return emptyList()
                if(r.packageName?.toString()!=ctx.packageName) return emptyList()
                fun walk(n:AccessibilityNodeInfo):List<Pair<String,Rect>> {
                    val label=n.text?.toString()?.trim().orEmpty()
                    val b=Rect().also{n.getBoundsInScreen(it)}
                    val own=if(n.isVisibleToUser && n.isEnabled && label.isNotEmpty() && !b.isEmpty) listOf(label to b) else emptyList()
                    return own+(0 until n.childCount).flatMap{i->n.getChild(i)?.let(::walk).orEmpty()}
                }
                return walk(r)
            }
            fun tapText(label:String) {
                var box:Rect?=null
                until("Provider menu did not expose "+label,6000){
                    box=popupText().firstOrNull{it.first.equals(label,true)}?.second
                    box!=null
                }
                val b=requireNotNull(box)
                touch(b.exactCenterX(),b.exactCenterY())
            }
            val format=Regex("""(\d{2,4})\s*[x×]\s*(\d{2,4})""")
            fun openQuality():List<String> {
                var box=icon()
                if(box==null) {
                    val b=main{bounds(surface)} ?: error("No visible video surface")
                    touch(b.left+b.width()*.28f,b.top+b.height()*.27f)
                    until("No Settings button on this public lesson",4000){box=icon();box!=null}
                }
                val b=requireNotNull(box)
                touch(b.exactCenterX(),b.exactCenterY())
                tapText("Quality")
                var choices=emptyList<String>()
                until("Provider quality submenu missing Auto or its resolution rows",6000){
                    choices=popupText().map{it.first}.filter{it.equals("Auto",true) || format.matches(it)}.distinct()
                    choices.any{it.equals("Auto",true)} && choices.count(format::matches)>=2
                }
                return choices
            }
            fun keepClock(start:Sample,now:Sample,wall:Long) {
                assertTrue("Quality action sought from "+start.position+" to "+now.position+" in "+wall+"ms",
                    now.position>=start.position-250 && now.position<=start.position+wall+1800)
            }
            var initial=sample()
            try {
                until("The public player did not produce a rendered video frame",30000){
                    initial=sample()
                    initial.playing && initial.w>0 && initial.h>0 && initial.frames>0
                }
            } catch(e:AssertionError){throw AssertionError("Before any quality action: "+initial,e)}
            // Auto is free to start at the lowest rendition. Capture it, but do not mistake small
            // initial output for a broken selector or require this network to upshift on demand.
            log("first rendered="+initial)
            val initialObserve=SystemClock.elapsedRealtime()+8000L
            while(initial.h<=240 && SystemClock.elapsedRealtime()<initialObserve){
                SystemClock.sleep(180)
                initial=sample()
            }
            val offeredTracks=main{
                decoder.currentTracks.groups.filter{it.type==androidx.media3.common.C.TRACK_TYPE_VIDEO}.flatMap{g->
                    (0 until g.length).map{i->val f=g.getTrackFormat(i)
                        f.width.toString()+"x"+f.height+"@"+f.frameRate+"/"+f.sampleMimeType+"/role="+f.roleFlags+
                            "/support="+g.isTrackSupported(i)
                    }
                }
            }
            log("provider track dimensions/rates="+offeredTracks)
            val wall=SystemClock.elapsedRealtime()
            assertEquals("Initial public quality must be adaptive",Int.MAX_VALUE,initial.maxH)
            val choices=openQuality()
            log("offered="+choices+"; initial="+initial)
            val low=choices.singleOrNull{format.matchEntire(it)?.groupValues?.get(2)=="240"}
                ?: error("Public lesson missing its advertised 240p row: "+choices)
            val width=format.matchEntire(low)!!.groupValues[1].toInt()
            val beforeManual=sample()
            log("before lower tap="+beforeManual)
            tapText(low)
            var manual=sample()
            var nextReport=0L
            try {
                // Media3's default maximum streaming buffer is 50 seconds, plus complete media
                // segments. Observe beyond the buffer that already existed before the visible tap.
                until("A 240p menu choice did not reach Media3 output beyond the pre-choice buffer",110000){
                    manual=sample()
                    if(manual.position>=nextReport) {
                        log("lower pending="+manual)
                        nextReport=manual.position+10000
                    }
                    manual.playing && manual.maxW==width && manual.maxH==240 && manual.w==width && manual.h==240 &&
                        manual.input==width.toString()+"x240" && manual.frames>0
                }
            } catch(e:AssertionError){throw AssertionError("After tapping "+low+": "+manual,e)}
            keepClock(initial,manual,SystemClock.elapsedRealtime()-wall)
            val manualFirst=manual
            until("Manual output failed to remain active with an advancing clock",9000){
                manual=sample()
                manual.playing && manual.w==width && manual.h==240 && manual.input==manualFirst.input &&
                    manual.frames>manualFirst.frames && manual.position>=manualFirst.position+1300
            }
            log("manual="+manualFirst+" then "+manual)
            assertTrue("Auto row disappeared on reopen",openQuality().any{it.equals("Auto",true)})
            val wallAuto=SystemClock.elapsedRealtime()
            val beforeAuto=sample()
            tapText("Auto")
            var resumed=sample()
            try {
                until("Auto did not remove the manual cap and continue playback",12000){
                    resumed=sample()
                    resumed.playing && resumed.maxW==Int.MAX_VALUE && resumed.maxH==Int.MAX_VALUE &&
                        resumed.w>0 && resumed.h>0 && resumed.position>=beforeAuto.position+1100
                }
            } catch(e:AssertionError){throw AssertionError("After tapping Auto: "+resumed,e)}
            // ABR (not the test) decides the post-Auto resolution. Observe a bounded interval;
            // continued low output is possible on a slow network and is not a forced-upshift defect.
            val observeUntil=SystemClock.elapsedRealtime()+(beforeAuto.bufferedTo-beforeAuto.position+18000L).coerceIn(25000L,85000L)
            while(resumed.h<=240 && SystemClock.elapsedRealtime()<observeUntil) {
                SystemClock.sleep(200)
                resumed=sample()
            }
            until("Post-Auto decoder stopped",9000){
                resumed=sample()
                resumed.playing && resumed.w>0 && resumed.h>0 && resumed.maxH==Int.MAX_VALUE &&
                    resumed.position>beforeAuto.position+1400
            }
            keepClock(beforeAuto,resumed,SystemClock.elapsedRealtime()-wallAuto)
            log("before Auto="+beforeAuto+"; Auto="+resumed)
            assertTrue("Changed lesson or task during quality selection",main{
                active()===classroom && classroom.taskId==task && classroom.intent.getStringExtra(ClassroomActivity.URL)==lesson
            })
            assertEquals("Quality selection touched another lesson's bookmark",neighbourBefore,store.position(neighbour))
        } finally {
            try{scenario.close()} finally {
                if(hadMarker) store.savePosition(lesson,priorMarker) else prefs.edit().remove("seconds:$lesson").commit()
            }
        }
    }
}
