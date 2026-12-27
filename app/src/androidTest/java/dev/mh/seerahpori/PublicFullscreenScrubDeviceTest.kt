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
    private fun waitForFullscreenInput(backTarget: Activity? = null): Long {
        var since = 0L
        var settledFor = 0L
        var coachAttempted = false
        until("Fullscreen must own input after the first-use Android tutorial",7000) {
            val appFocused = main {
                val a = active()
                a != null && a.hasWindowFocus() && (backTarget == null || a === backTarget)
            }
            if (appFocused && backTarget == null) return@until true
            val window = inst.uiAutomation.rootInActiveWindow
            val pkg = window?.packageName?.toString()
            val now = SystemClock.elapsedRealtime()
            if (backTarget != null && appFocused && pkg == backTarget.packageName) {
                if (since == 0L) since = now
                settledFor = now - since
                // A fresh immersive window briefly reported app focus before Android took it.
                // Back is a global key: wait for both the actual input owner and the Activity.
                return@until settledFor >= 450L
            }
            since = 0L
            if(window!=null && (pkg=="android" || pkg=="com.android.systemui")) {
                fun nodes(n:AccessibilityNodeInfo):List<AccessibilityNodeInfo> =
                    listOf(n)+(0 until n.childCount).flatMap{i->n.getChild(i)?.let(::nodes).orEmpty()}
                val all=nodes(window)
                val coach=all.any{n->
                    val s=n.text?.toString().orEmpty().lowercase()
                    "full screen" in s || "fullscreen" in s || ("exit" in s && "swipe" in s)
                }
                if(coach && !coachAttempted) all.singleOrNull{ it.isEnabled && it.text?.toString().equals("Got it",true) }?.let { button->
                    // Android-owned tutorial: use its advertised click action, not app-window input injection.
                    if(button.isClickable && button.isVisibleToUser) {
                        coachAttempted=true
                        val accepted=button.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                        inst.sendStatus(2,Bundle().apply{putString("stream","\nINPUT_TRACE fullscreen-tutorial: owner="+pkg+" recognized text + visible Got it id="+button.viewIdResourceName+" accepted="+accepted+" once\n")})
                    }
                }
            }
            false
        }
        return settledFor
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
            evidence("Paused in landscape before checking the Android Back input owner")
            val ownershipMillis=waitForFullscreenInput(home)
            val owner=inst.uiAutomation.rootInActiveWindow?.packageName?.toString()
            val focused=main { active()===home && home.hasWindowFocus() }
            assertTrue("Lost the classroom input window before the single Back: owner="+owner+", appFocused="+focused,
                owner==home.packageName && focused)
            inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            inst.sendStatus(2,Bundle().apply { putString("stream","Single Android Back dispatched after fullscreen owner="+owner+
                ", classroom focused="+focused+", stable owner "+ownershipMillis+"ms.\n") })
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

    // Diagnostic only: package identifiers, app/view identity and public fixture state, not URLs or media.
    private fun trace(phase:String, detail:String) {
        val owner=inst.uiAutomation.rootInActiveWindow?.packageName?.toString() ?: "none"
        inst.sendStatus(2,Bundle().apply{putString("stream","\nINPUT_TRACE "+phase+" at="+SystemClock.uptimeMillis()+
            " owner="+owner+" "+detail+"\n")})
    }
    private fun focusAfterFailure() = android.os.ParcelFileDescriptor.AutoCloseInputStream(
        inst.uiAutomation.executeShellCommand("dumpsys window")).bufferedReader().useLines { lines ->
        lines.filter{it.contains("mCurrentFocus=") || it.contains("mFocusedApp=")}.take(6).joinToString(" | "){it.trim()}
    }
    private fun classroomTrace(classroom:Activity, expectedTask:Int, expectedLesson:String, engine:BunnyStreamPlayer):String=main {
        val a=active()
        val decoder=find(classroom.window.decorView){it as? BunnyStreamPlayer}
        val p=bounds(picture(classroom))
        val d=classroom.window.decorView
        "resumed="+(a?.javaClass?.simpleName ?: "none")+" targetInstance="+(a===classroom)+
            " stage="+ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(classroom)+
            " focus="+classroom.hasWindowFocus()+" task="+classroom.taskId+"/"+expectedTask+
            " sameLesson="+(classroom.intent.getStringExtra(ClassroomActivity.URL)==expectedLesson)+
            " sameDecoder="+(decoder===engine)+" pip="+classroom.isInPictureInPictureMode+
            " orientation="+classroom.resources.configuration.orientation+" decor="+d.width+"x"+d.height+
            " picture="+(p?.toShortString() ?: "none")+" playing="+engine.isPlaying()+" timeMs="+engine.getCurrentPosition()
    }

    private fun returnFromOverview(label:String,launcher:String) {
        fun nodes(n:AccessibilityNodeInfo):List<AccessibilityNodeInfo> =
            listOf(n)+(0 until n.childCount).flatMap{i->n.getChild(i)?.let(::nodes).orEmpty()}
        fun caption(n:AccessibilityNodeInfo):String =
            listOfNotNull(n.text?.toString(),n.contentDescription?.toString()).joinToString(" ")
        fun ids(all:List<AccessibilityNodeInfo>)=all.asSequence().filter{it.isVisibleToUser}.mapNotNull{it.viewIdResourceName?.substringAfterLast('/')}.toSet()
        fun tip(all:List<AccessibilityNodeInfo>, controls:Set<String>):String? {
            if("arrow" !in controls || "text" !in controls || "task" in controls || "overview_panel" in controls) return null
            return all.singleOrNull{it.isVisibleToUser && it.viewIdResourceName==launcher+":id/text"}?.text?.toString()?.take(160)
        }
        var seen=""
        try { inst.uiAutomation.waitForIdle(300,2500) } catch(_:java.util.concurrent.TimeoutException) { /* inspect the actual window below */ }
        var beforeState=""
        var stableSince=0L
        var tipEver=false
        try { until("Single Overview key needs the launcher's actual Home workspace (not its first-use tip)",14000) {
            if(android.os.Build.VERSION.SDK_INT>=33) inst.uiAutomation.clearCache()
            val w=inst.uiAutomation.rootInActiveWindow
            val all=if(w?.packageName?.toString()==launcher) nodes(w) else emptyList()
            val controls=ids(all)
            val notice=tip(all,controls)
            val candidate=(("workspace" in controls) || ("hotseat" in controls)) &&
                "overview_panel" !in controls && "task" !in controls && notice==null
            val now=SystemClock.uptimeMillis()
            if(!candidate) stableSince=0L else if(stableSince==0L) stableSince=now
            val state="controls="+controls.take(30)+" tip="+notice
            if(state!=beforeState) { beforeState=state
                if(notice!=null) {tipEver=true;trace("launcher-tip-before-switch-no-gesture",state)}
            }
            candidate && now-stableSince>=450
        } } catch(e:AssertionError) { trace("launcher-before-switch-no-action",beforeState+" "+focusAfterFailure());throw e }
        trace("overview-before-one-switch","resolvedLauncher="+launcher+" firstUseTipObserved="+tipEver+" "+beforeState)
        systemInput("input keyevent KEYCODE_APP_SWITCH")
        var afterTip:String?=null
        // Keep the original nine seconds for card discovery. On this fresh Pixel image, the
        // identified Launcher education layer can outlast that entire interval. Let just that
        // exact layer finish once without sending an input or accepting it as a task card.
        val ordinaryMillis=9000L
        val educationMillis=12000L
        val searchStart=SystemClock.elapsedRealtime()
        var observedEducation=0L
        var educationSeen=false
        val pixelEducationControls=setOf("content","launcher","drag_layer","text","arrow")
        fun isPixelEducation(pkg:String?, controls:Set<String>, message:String?) =
            launcher=="com.google.android.apps.nexuslauncher" && pkg==launcher &&
                controls==pixelEducationControls && message=="Select text and images to copy, share, and more"
        try {
            until("No labelled Seerahpori task in Android Overview",ordinaryMillis+educationMillis) {
                if(SystemClock.elapsedRealtime()-searchStart-observedEducation>=ordinaryMillis)
                    fail("No labelled Seerahpori task within the original nine-second card-search budget")
                if(android.os.Build.VERSION.SDK_INT>=33) inst.uiAutomation.clearCache()
                val r=inst.uiAutomation.rootInActiveWindow ?: return@until false
                val pkg=r.packageName?.toString()
                if(pkg!=launcher && pkg!="com.android.systemui") return@until false
                val all=nodes(r)
                val controls=ids(all)
                val message=if(pkg==launcher) tip(all,controls) else null
                if(message!=null && message!=afterTip) {afterTip=message;trace("launcher-tip-after-switch-no-extra-gesture","controls="+controls.take(30)+" text="+message)}
                if(isPixelEducation(pkg,controls,message)) {
                    assertFalse("First-use Pixel education reappeared; refusing another wait or action",educationSeen)
                    educationSeen=true
                    val appeared=SystemClock.elapsedRealtime()
                    until("Identified Pixel education did not clear in twelve seconds; no card tapped",educationMillis) {
                        if(android.os.Build.VERSION.SDK_INT>=33) inst.uiAutomation.clearCache()
                        val current=inst.uiAutomation.rootInActiveWindow
                        val currentPkg=current?.packageName?.toString()
                        val currentNodes=if(current!=null && currentPkg==launcher) nodes(current) else emptyList()
                        val currentControls=ids(currentNodes)
                        !isPixelEducation(currentPkg,currentControls,tip(currentNodes,currentControls))
                    }
                    observedEducation=(SystemClock.elapsedRealtime()-appeared).coerceAtMost(educationMillis)
                    trace("launcher-first-use-cleared-passively","observedMs="+observedEducation+
                        " cardSearchBudgetMs="+ordinaryMillis+" no-extra-input=true")
                    return@until false // re-read the foreground and the labelled card; never tap a stale node
                }
                val screen=Rect().also{r.getBoundsInScreen(it)}
                fun box(n:AccessibilityNodeInfo)=Rect().also{n.getBoundsInScreen(it)}
                val labelled=all.filter{it.isVisibleToUser && caption(it).contains(label,true)}
                seen="launcher="+pkg+", labelled="+labelled.map{(it.viewIdResourceName?:it.className).toString()+":"+box(it)}+
                    ", visible controls="+all.filter{it.isVisibleToUser}.mapNotNull{it.viewIdResourceName?.substringAfterLast('/')}.distinct().take(25)
                // The card, not a tiny context-menu/app icon. Restrict the destination to a
                // genuinely labelled card or its task-thumbnail ancestor in the system overview.
                if("overview_panel" !in controls && "snapshot" !in controls) return@until false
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
                trace("overview-before-one-card-tap","target="+target.className+" id="+target.viewIdResourceName+" labelled="+caption(target).contains(label,true)+" box="+b.toShortString()+" rootBounds="+screen.toShortString()+" "+seen)
                systemInput("input tap "+b.centerX()+" "+b.centerY())
                true
            }
            return
        } catch(e:AssertionError) {
            trace("overview-no-target-no-card-tap",seen+" "+focusAfterFailure())
            throw AssertionError("Overview: "+seen,e)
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
                trace("overview-before-home-readiness",classroomTrace(classroom,task,lesson,engine))
                val homeOwned=waitForFullscreenInput(classroom)
                val before=at() // no tracing or accessibility poll between this clock and the one global key
                systemInput("input keyevent KEYCODE_HOME")
                inst.sendStatus(2,Bundle().apply{putString("stream","\nINPUT_TRACE single Home: last input owner and focused classroom agreed for "+homeOwned+"ms, before="+before+"ms\n")})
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
                trace("overview-stopped-before-navigation",classroomTrace(classroom,task,lesson,engine))
                try { returnFromOverview(label,launcher!!) } catch(e:AssertionError) {
                    trace("overview-navigation-failed",classroomTrace(classroom,task,lesson,engine));throw e
                }
                try {
                    until("Overview must return the existing classroom, same lesson, task, decoder and landscape surface"){fullscreen()}
                } catch(e:AssertionError) {
                    trace("overview-return-failed",classroomTrace(classroom,task,lesson,engine)+" "+focusAfterFailure());throw e
                }
                trace("overview-returned",classroomTrace(classroom,task,lesson,engine))
                waitForFullscreenInput()
                val foreground=at()
                still("Re-entered fullscreen without a Play tap",stopped)
                trace("overview-before-back-readiness",classroomTrace(classroom,task,lesson,engine))
                val backOwned=waitForFullscreenInput(classroom)
                inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                inst.sendStatus(2,Bundle().apply{putString("stream","\nINPUT_TRACE single Back: last input owner and focused classroom agreed for "+backOwned+"ms\n")})
                try { until("Back must exit only fullscreen and restore this same inline classroom and orientation"){main{
                    same() && classroom.resources.configuration.orientation==original && root(classroom)?.second?.let{node(it,"seek")}!=null
                }} } catch(e:AssertionError) {
                    trace("overview-single-back-failed",classroomTrace(classroom,task,lesson,engine)+" "+focusAfterFailure());throw e
                }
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

    /** Touch the actual inline control. No setting a view-model, SDK volume or Android stream from the test. */
    private fun touchVolume(a:Activity,fraction:Float,dragTo:Float=fraction) {
        var geometry:FloatArray?=null
        until("Playing public preview has no adjustable lesson-volume slider",7000){main{
            val (v,tree)=root(a) ?: return@main false
            val control=node(tree,"lesson-volume") ?: return@main false
            val b=control.boundsInRoot
            if(b.width<80f || b.height<15f) return@main false
            val loc=IntArray(2);v.getLocationOnScreen(loc)
            geometry=floatArrayOf(loc[0]+b.left,loc[1]+b.center.y,b.width)
            true
        }}
        val (left,y,width)=requireNotNull(geometry)
        touch(left+width*fraction,y,left+width*dragTo)
    }

    private fun sdkSurface(a:Activity)=picture(a) as net.bunny.bunnystreamplayer.ui.widget.BunnyPlayerView

    private fun tapSdkMute(a:Activity) {
        fun icon()=main{
            val id=a.resources.getIdentifier("bunny_mute","id",a.packageName)
            if(id==0) null else bounds(a.findViewById<View>(id))
        }
        var box=icon()
        if(box==null) {
            val area=main{requireNotNull(bounds(picture(a)))}
            touch(area.left+area.width()*.28f,area.top+area.height()*.27f)
            until("Provider mute button was not visible on this public lesson",4000){box=icon();box!=null}
        }
        val b=requireNotNull(box)
        touch(b.exactCenterX(),b.exactCenterY())
    }

    @Test fun inlineVolumeChangesOnlyTheCurrentLessonAndTheSdkMuteButtonRestoresIt() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("publicPreview")=="yes")
        val ctx=inst.targetContext
        val prefs=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        assertTrue(prefs.getBoolean("upgradeTest",false))
        val book=courses.first()
        val lesson=book.preview(book.samples[1])
        val neighbour=book.preview(book.samples.first())
        val store=StudyStore(ctx)
        val old=listOf(lesson,neighbour).associateWith{prefs.contains("seconds:"+it) to store.position(it)}
        val audio=ctx.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        val systemVolume=audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
        val scenario=ActivityScenario.launch<ClassroomActivity>(Intent(ctx,ClassroomActivity::class.java).putExtra(ClassroomActivity.URL,lesson))
        try {
            val a=main{active() as ClassroomActivity}
            clickTag("start-android-video")
            var sdkView:BunnyStreamPlayer?=null
            until("Public lesson did not play before checking volume",60000){main{
                sdkView=find(a.window.decorView){it as? BunnyStreamPlayer}
                sdkView?.let{it.isPlaying() && it.getCurrentPosition()>2500L && it.getDuration()>30000L}==true
            }}
            val surface=main{sdkSurface(a)}
            val sdk=main{requireNotNull(surface.bunnyPlayer)}
            val player=main{requireNotNull(surface.player)}
            assertTrue("Provider did not enable Volume on this guest lesson",main{sdk.playerSettings?.volumeEnabled==true})
            val speed=main{player.playbackParameters.speed}
            fun observe():Pair<Float,Long> =main{
                assertSame("Lesson volume switched the SDK player",player,surface.player)
                assertSame("Lesson volume switched the lesson view",sdkView,find(a.window.decorView){it as? BunnyStreamPlayer})
                assertEquals("Volume setting disagrees with Media3",sdk.getVolume(),player.volume,.001f)
                assertEquals("Changing volume changed speed",speed,player.playbackParameters.speed,.001f)
                assertEquals("Changing lesson volume changed the phone media volume",systemVolume,
                    audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC))
                player.volume to player.currentPosition
            }
            fun shown():Float?=main{
                root(a)?.second?.let{node(it,"lesson-volume")}?.config
                    ?.getOrNull(SemanticsProperties.ProgressBarRangeInfo)?.current
            }
            fun matchUi(expect:Float)=until("Slider did not reflect real player volume "+expect,4000){
                shown()?.let{abs(it/100f-expect)<.012f}==true
            }
            fun log(s:String)=inst.sendStatus(2,Bundle().apply{putString("stream","\nPublic volume: "+s+"\n")})
            val (initial,from)=observe()
            val started=SystemClock.elapsedRealtime()
            touchVolume(a,.35f)
            until("Physical volume tap did not set an intermediate player gain"){observe().first in .25f.. .45f}
            val low=observe().first
            matchUi(low)
            until("Lowering volume paused or restarted the lesson",7000){main{player.isPlaying} && observe().second>from+1100L}
            val lowerAt=observe().second
            assertTrue("Changing volume sought ahead",lowerAt<=from+(SystemClock.elapsedRealtime()-started)*speed+1400)
            log("playing "+initial+" -> "+low+", clock "+from+" -> "+lowerAt+"ms; phone media="+systemVolume+", speed="+speed)
            clickTag("play-pause")
            until("Official preview did not pause"){!main{player.isPlaying}}
            val paused=observe().second
            touchVolume(a,.75f)
            until("Paused slider did not change real gain"){observe().first in .65f.. .85f}
            val high=observe().first
            assertTrue("Two volume positions gave the same gain",high-low>.20f)
            matchUi(high)
            tapSdkMute(a)
            until("Provider Mute did not silence the same player"){observe().first==0f && main{sdk.isMuted()}}
            matchUi(0f)
            tapSdkMute(a)
            until("Provider Unmute did not restore the learner's previous level"){abs(observe().first-high)<.001f && !main{sdk.isMuted()}}
            matchUi(high)
            log("paused gain="+high+", SDK icon muted to 0 and restored "+observe().first)
            // Material3 1.4.0 enlarges the horizontal accessibility box beyond the pointer track.
            // Use the slider's actual SetProgress action for an exact one-step change to zero.
            assertTrue("The learner's slider must offer an accessible exact minimum",main{
                root(a)?.second?.let{node(it,"lesson-volume")}?.config
                    ?.getOrNull(SemanticsActions.SetProgress)?.action?.invoke(0f)==true
            })
            until("Setting the learner's slider to its minimum did not mute the SDK"){observe().first==0f && main{sdk.isMuted()}}
            matchUi(0f)
            tapSdkMute(a)
            until("SDK Unmute after slider zero did not restore prior gain"){abs(observe().first-high)<.001f}
            matchUi(high)
            // Independently exercise the actual physical endpoint. Start inside the visible slider
            // and drag past its left end: a captured pointer is not a tap outside the track.
            touchVolume(a,.75f,-.04f)
            try { until("Dragging the real slider to its left stop did not mute the lesson"){observe().first==0f && main{sdk.isMuted()}} }
            catch(e:AssertionError) { throw AssertionError("After physical end drag: SDK/Media3="+observe()+", visible percent="+shown(),e) }
            matchUi(0f)
            touchVolume(a,.75f)
            until("A physical tap must restore the same intermediate level from a silent slider"){abs(observe().first-high)<.001f && !main{sdk.isMuted()}}
            matchUi(high)
            assertFalse("Adjusting paused volume started the lesson",main{player.isPlaying})
            assertTrue("Adjusting paused volume moved the lesson",abs(observe().second-paused)<=250L)
            log("paused "+low+" -> "+high+" -> SDK mute 0 -> "+high+" -> accessible zero -> "+high+" -> physical drag to zero -> "+high+" at "+paused+"ms")
            assertEquals("Changing volume touched the neighbouring bookmark",old.getValue(neighbour).second,store.position(neighbour))
            // Navigate using the classroom's actual Previous button to a second known free preview.
            clickTag("previous")
            clickTag("start-android-video")
            until("Second public preview never played on a fresh decoder",60000){main{
                val next=find(a.window.decorView){it as? BunnyStreamPlayer}
                next!=null && next!==sdkView && next.isPlaying() && next.getCurrentPosition()>1100 &&
                    sdkSurface(a).player?.let{it!==player && it.volume==initial}==true
            }}
            assertEquals("New lesson changed phone volume",systemVolume,audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC))
            log("neighbouring public lesson started on new decoder at "+initial+"; phone media still "+systemVolume)
        } finally {
            try { scenario.close() } finally {
                old.forEach{(url,marker)->if(marker.first) store.savePosition(url,marker.second) else prefs.edit().remove("seconds:"+url).commit()}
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
            touchVolume(classroom,.40f)
            until("Public lesson gain did not change before PiP"){main{sdkSurface(classroom).player?.volume?.let{it in .30f.. .50f}==true}}
            val gain=main{requireNotNull(sdkSurface(classroom).player).volume}
            fun inPip()=main{classroom.isInPictureInPictureMode}
            fun same()=classroom.taskId==task && classroom.intent.getStringExtra(ClassroomActivity.URL)==lesson &&
                find(classroom.window.decorView){it as? BunnyStreamPlayer}===engine
            fun log(s:String)=inst.sendStatus(2,Bundle().apply{putString("stream","\n"+s+"\n")})
            fun enterByTap(settledAfterExpand:Boolean=false) {
                assertFalse("Already in PiP before explicit tap",inPip())
                val id=classroom.resources.getIdentifier("bunny_pip","id",classroom.packageName)
                fun button():View?=if(id==0) null else classroom.findViewById<View>(id)
                fun icon()=main{bounds(button())}
                fun buttonTrace():String = main {
                    val v=button();val b=Rect();val global=bounds(v);val xy=IntArray(2);v?.getLocationOnScreen(xy)
                    var a=1f;var parent:View?=v;while(parent!=null){a*=parent.alpha;parent=parent.parent as? View}
                    "shown="+v?.isShown+" attached="+v?.isAttachedToWindow+" enabled="+v?.isEnabled+" clickable="+v?.isClickable+
                        " alpha="+a+" local="+(if(v?.getLocalVisibleRect(b)==true)b.toShortString() else "none")+
                        " global="+global?.toShortString()+" xy="+xy.joinToString(",")+" size="+v?.width+"x"+v?.height
                }
                var iconBox=icon()
                if(settledAfterExpand) trace("pip-before-passive-paused-transition",classroomTrace(classroom,task,lesson,engine)+" "+buttonTrace()+" initialRect="+iconBox?.toShortString())
                // Pausing the SDK can already start revealing its chrome. A picture tap during
                // that transition toggles the controls instead of merely revealing them. Observe
                // this arm without any picture gesture; if the button never settles the test fails.
                if(iconBox==null && !settledAfterExpand) {
                    val b=main{bounds(picture(classroom))} ?: error("No visible public lesson")
                    touch(b.left+b.width()*.28f,b.top+b.height()*.27f)
                }
                if(settledAfterExpand) {
                    // The focus comparison observed the SDK icon growing from a clipped
                    // sliver during reveal. Sample the actual on-screen target before the
                    // single tap. No retry, programmatic click or extra PiP transition time.
                    var prior:Rect?=null
                    var since=0L
                    val samples=mutableListOf<String>()
                    var last=""
                    try { until("No settled, focused PiP button after expansion",4000) {
                        val next=main {
                            val v=button() ?: return@main null
                            if(active()!==classroom || !classroom.hasWindowFocus() || classroom.isInPictureInPictureMode ||
                                !v.isShown || !v.isAttachedToWindow || !v.isClickable || !v.isEnabled) return@main null
                            var alpha=1f;var parent:View?=v
                            while(parent!=null){alpha*=parent.alpha;parent=parent.parent as? View}
                            val box=Rect()
                            if(alpha<.98f || !v.getLocalVisibleRect(box) || box.isEmpty) return@main null
                            val xy=IntArray(2);v.getLocationOnScreen(xy);box.offset(xy[0],xy[1])
                            box
                        }
                        val now=SystemClock.uptimeMillis()
                        if(next==null || next!=prior){prior=next;since=now}
                        iconBox=next
                        val sample=main{"focused="+classroom.hasWindowFocus()+" active="+(active()===classroom)+" pip="+classroom.isInPictureInPictureMode}+" "+buttonTrace()
                        if(sample!=last && samples.size<18) samples.add(now.toString()+":"+sample)
                        last=sample
                        next!=null && now-since>=350
                    } } catch(e:AssertionError) {
                        trace("pip-unsettled-no-pip-tap",classroomTrace(classroom,task,lesson,engine)+" "+focusAfterFailure()+" samples="+samples.joinToString(" | "));throw e
                    }
                    trace("pip-no-reveal-before-one-paused-tap",classroomTrace(classroom,task,lesson,engine)+" samples="+samples.joinToString(" | "))
                } else if(iconBox==null) {
                    until("Provider PiP control not visible on this public lesson",4000){iconBox=icon();iconBox!=null}
                }
                val b=requireNotNull(iconBox)
                touch(b.exactCenterX(),b.exactCenterY())
                if(settledAfterExpand) log("Single paused PiP tap on settled focused screen bounds "+b.toShortString())
                until("Tapping the visible provider PiP button did not pin the classroom",9000){inPip()}
                until("Pinned window must show only the same decoder, not the curriculum or transport",9000){main{
                    val decor=classroom.window.decorView
                    val pic=picture(classroom)
                    val tree=root(classroom)?.second
                    same() && tree!=null && node(tree,"next")==null && node(tree,"seek")==null && node(tree,"lesson-volume")==null &&
                        sdkSurface(classroom).player?.volume==gain &&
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
                        sdkSurface(classroom).player?.volume==gain &&
                        root(classroom)?.second?.let{node(it,"seek")!=null && node(it,"next")!=null && node(it,"lesson-volume")!=null}==true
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
            enterByTap(settledAfterExpand=true)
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
}
