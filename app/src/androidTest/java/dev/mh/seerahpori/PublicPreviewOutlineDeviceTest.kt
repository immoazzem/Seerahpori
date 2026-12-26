package dev.mh.seerahpori

import android.app.Activity
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowInsets
import android.view.inspector.WindowInspector
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import net.bunny.bunnystreamplayer.ui.BunnyStreamPlayer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/** Actual guest Home → a free lesson → the publisher's public outline. No /learn URLs or account actions. */
@RunWith(AndroidJUnit4::class)
class PublicPreviewOutlineDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val ins get()=InstrumentationRegistry.getInstrumentation()
    private fun activity():Activity?=ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).singleOrNull()
    private fun player(v:View):BunnyStreamPlayer? {
        if(v is BunnyStreamPlayer) return v
        if(v is ViewGroup) for(i in 0 until v.childCount) player(v.getChildAt(i))?.let{return it}
        return null
    }
    private var classroom:ClassroomActivity?=null
    private data class SampleClock(val view:BunnyStreamPlayer,val millis:Long,val playing:Boolean)
    private fun clock():SampleClock? {
        var value:SampleClock?=null
        ins.runOnMainSync{
            (activity() as? ClassroomActivity)?.let{classroom=it}
            classroom?.window?.decorView?.let(::player)?.let {
            value=SampleClock(it,it.getCurrentPosition(),it.isPlaying())
        }}
        return value
    }
    private fun awaitTag(t:String,ms:Long=18000) {
        // The old Home activity may have detached its Compose root before the new
        // classroom attaches its own. An empty poll is not success: the exact tag
        // must still arrive before the original deadline, and other errors propagate.
        ui.waitUntil(ms){ui.onAllNodesWithTag(t).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()}
    }
    private var outline:PublicPreviewOutlineActivity?=null
    private val life get()=ActivityLifecycleMonitorRegistry.getInstance()
    private data class Front(val resumed:String,val focus:String,val outlineStage:String,val task:Int,
        val onOutline:Boolean,val onClass:Boolean,val destroyed:Boolean,val ime:Boolean?)
    private fun front():Front {
        lateinit var result:Front
        ins.runOnMainSync {
            val a=activity()
            val o=outline
            val roots=WindowInspector.getGlobalWindowViews().filter{it.isAttachedToWindow && it.hasWindowFocus()}
            val decor=a?.window?.decorView
            val focused=roots.singleOrNull()
            val owner=when {
                focused==null -> "none/multiple:"+roots.size
                o!=null && focused===o.window.decorView -> "outline"
                classroom!=null && focused===classroom?.window?.decorView -> "classroom"
                focused===decor && a!=null -> a.javaClass.simpleName
                else -> "other"
            }
            result=Front(a?.javaClass?.simpleName ?: "none/multiple",owner,
                o?.let{life.getLifecycleStageOf(it).name} ?: "none",a?.taskId ?: -1,
                a===o && o!=null && owner=="outline",a===classroom && classroom!=null && owner=="classroom",
                o?.isDestroyed==true,focused?.rootWindowInsets?.isVisible(WindowInsets.Type.ime()))
        }
        return result
    }
    private fun note(message:String) {
        ins.sendStatus(2,Bundle().apply{putString("stream","OUTLINE-QA "+message+"\n")})
    }
    private fun shell(command:String):String=android.os.ParcelFileDescriptor.AutoCloseInputStream(
        ins.uiAutomation.executeShellCommand(command)).bufferedReader().use { it.readText() }
    private fun snapshot(label:String) {
        val wm=shell("dumpsys window")
        val am=shell("dumpsys activity activities")
        val im=shell("dumpsys input_method")
        val kinds=listOf("PublicPreviewOutlineActivity","ClassroomActivity","MainActivity","InputMethod","SystemUI","Launcher")
        fun owner(line:String?)=if(line==null) "unavailable" else kinds.firstOrNull{line.contains(it,true)} ?: "other"
        val hist=am.lineSequence().filter{it.contains("Hist #") && it.contains("dev.mh.seerahpori/")}.map{owner(it)}.toList()
        fun flag(n:String)=Regex(n+"=(true|false|0x[0-9a-fA-F]+|[0-9]+)").find(im)?.groupValues?.get(1) ?: "unavailable"
        val nodes=runCatching {ui.onAllNodesWithTag("preview-outline-search").fetchSemanticsNodes().size}.getOrDefault(-1)
        note(label+" "+front()+" composeSearch="+nodes+" osTop="+owner(am.lineSequence().firstOrNull{it.contains("topResumedActivity") || it.contains("mResumedActivity")})+
            " stack="+hist+" wmFocus="+owner(wm.lineSequence().firstOrNull{it.contains("mCurrentFocus=")})+
            " imeTarget="+owner(wm.lineSequence().firstOrNull{it.contains("mImeInputTarget")})+" inputShown="+flag("mInputShown")+
            " showRequested="+flag("mShowRequested")+" imeWindowVis="+flag("mImeWindowVis"))
    }
    private fun until(ms:Long, test:()->Boolean):Boolean {
        val end=SystemClock.elapsedRealtime()+ms
        while(SystemClock.elapsedRealtime()<end) { if(test()) return true;SystemClock.sleep(65) }
        return test()
    }
    private fun isBack()=front().let{it.onClass && it.destroyed}
    private fun openOutline() {
        ui.onNodeWithTag("preview-course-outline").performClick()
        awaitTag("preview-outline-search",35000)
        ins.runOnMainSync { outline=activity() as? PublicPreviewOutlineActivity }
        assertNotNull("The resumed Activity must be the outline itself",outline)
        assertTrue("The outline's own decor must have window focus",until(8000){front().onOutline})
    }
    private fun editAndSubmit(query:String) {
        ui.onNodeWithTag("preview-outline-search").performTextInput(query)
        ui.onNodeWithTag("preview-outline-search").performImeAction()
    }
    private fun closeControl(label:String) {
        assertTrue("Never tap a back control on the wrong destination",front().onOutline)
        ui.onNodeWithContentDescription("Back to lesson").assertIsDisplayed().performTouchInput{click()}
        val ok=until(8000,::isBack)
        snapshot(label)
        assertTrue("Visible Back to lesson did not return to the original classroom: "+front(),ok)
    }
    private fun compareSystemBack(label:String):Boolean {
        val o=outline!!
        // Observe only; never register an alternative AndroidX/predictive Back consumer.
        ins.runOnMainSync {
            val previous=o.window.callback
            o.window.callback=object:android.view.Window.Callback by previous {
                override fun dispatchKeyEvent(e:android.view.KeyEvent):Boolean {
                    val handled=previous.dispatchKeyEvent(e)
                    if(e.keyCode==android.view.KeyEvent.KEYCODE_BACK)
                        android.util.Log.i("OutlineNav","outline window BACK action="+e.action+" handled="+handled)
                    return handled
                }
            }
        }
        val mark="BEGIN "+label
        android.util.Log.i("OutlineNav",mark)
        snapshot(label+":before")
        var before=front()
        assertTrue("Wrong system Back target: "+before,before.onOutline && before.ime!=null)
        fun send()=ins.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        if(before.ime==true) {
            assertTrue("Android refused IME Back",send())
            assertTrue("Visible IME did not leave",until(8000){isBack() || front().let{it.onOutline && it.ime==false}})
            snapshot(label+":after-visible-ime-back")
            if(isBack()) return true
        }
        before=front()
        assertTrue("No app Back without known focus and hidden IME: "+before,before.onOutline && before.ime==false)
        val accepted=send()
        val returned=until(8000,::isBack)
        snapshot(label+":after accepted="+accepted+" returned="+returned)
        // Only these fixed, non-content tags from our own disposable app may enter the public log.
        val lines=shell("logcat -d -v brief -s OutlineNav:I ImeTracker:I").lineSequence().toList()
        val at=lines.indexOfLast{it.contains(mark)}
        val span=if(at<0) emptyList() else lines.drop(at+1)
        val callbacks=span.filter{it.contains("OutlineNav")}.map{it.substringAfter("): ").take(110)}
        val ime=span.filter{it.contains("ImeTracker") && it.contains("dev.mh.seerahpori")}.mapNotNull{
            Regex("onRequestHide|onRequestShow|onShown|onHidden|onCancelled|onFailed").find(it)?.value
        }
        note(label+":trace marker="+(at>=0)+" app="+callbacks+" imeEvents="+ime)
        return accepted && returned
    }
    @Test fun systemBackAndVisibleCloseReturnToTheOriginalPausedClassroom()=exercise(false)
    @Test fun verifiedSiblingOpensIdleIndependentlyOfSystemBack()=exercise(true)
    private fun exercise(switch:Boolean) {
        val prefs=ins.targetContext.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        assertTrue("Only the disposable upgrade fixture is eligible",prefs.getBoolean("upgradeTest",false))
        val c=courses.first()
        val shown=c.preview(c.samples[1])
        val sibling=c.preview(c.samples.first())
        val old=listOf(shown,sibling).associateWith{key->prefs.contains("seconds:"+key) to prefs.getInt("seconds:"+key,0)}
        val recent=prefs.getString("last-public",null)
        val previewDoc=Student.fetch(shown)
        val target=previewDoc.select("main a[href]").single{it.text()=="কোর্সের বিস্তারিত দেখুন"}.absUrl("href")
        assertEquals(c.url,target)
        val course=PublicCourseDetails.fetch(target)
        val modules=course.select("details.curriculum__module")
        val rows=modules.select("li.curriculum__lesson")
        val free=rows.select("a.curriculum__watch[href]")
        assertTrue("The published course lists more than its free samples",rows.size>c.samples.size)
        assertEquals(1,free.count{it.absUrl("href")==shown})
        val alternate=free.single{it.absUrl("href")==sibling}.closest("li")!!
        fun text(row:org.jsoup.nodes.Element,cls:String)=row.selectFirst("."+cls)!!.text()
        val locked=rows.first{!it.hasClass("is-free") && it.select("a.curriculum__watch[href]").isEmpty()}
        val lockedName=text(locked,"curriculum__lesson-title")
        val siblingNumber=text(alternate,"curriculum__lesson-no").western().substringAfterLast(' ')
        ui.onNodeWithTag("home-list").performScrollToNode(hasTestTag("course-0"));ui.onNodeWithTag("course-0").performClick()
        ui.onNodeWithTag("lesson-1").performScrollTo().performClick()
        try {
            awaitTag("start-android-video",50000)
            ui.onNodeWithTag("start-android-video").performClick()
            ui.waitUntil(55000){clock()?.let{it.playing && it.millis>4200}==true}
            val initialPlayer=clock()!!.view
            openOutline()
            ui.waitUntil(5000){clock()?.playing==false}
            val paused=clock()!!.millis
            assertSame("Classroom retains its own player",initialPlayer,clock()!!.view)
            val total=modules.size.toString()+" modules · "+rows.size+" classes"
            ui.onNodeWithText(total).assertExists()
            fun checkPaused() {
                assertTrue("Classroom must be resumed and the precise old outline destroyed",isBack())
                awaitTag("preview-course-outline")
                val after=clock()!!
                assertSame(initialPlayer,after.view);assertFalse(after.playing)
                assertTrue("No progress underneath the outline",abs(after.millis-paused)<700)
            }
            fun readLocked() {
                editAndSubmit(lockedName)
                val lockedRow=ui.onNode(hasTestTag("outline-reference") and hasAnyDescendant(hasText(lockedName)),useUnmergedTree=true)
                lockedRow.assertExists().assertHasNoClickAction().assert(!hasAnyDescendant(hasClickAction()))
                ui.onAllNodesWithTag("outline-play:"+sibling).assertCountEquals(0)
            }
            if(switch) {
                editAndSubmit(siblingNumber)
                val choice=hasTestTag("outline-play:"+sibling)
                ui.onNodeWithTag("preview-outline-rows").performScrollToNode(choice)
                ui.onNode(choice).assertIsDisplayed().performTouchInput{click()}
                awaitTag("start-android-video",50000)
                assertTrue("Chosen outline finished and original classroom has focus",until(8000,::isBack))
                assertTrue(ui.onAllNodesWithText(c.samples.first().en).fetchSemanticsNodes().isNotEmpty())
                ui.onNodeWithText("Free lesson "+c.samples.first().number).assertExists()
                ui.onNodeWithText("Free lesson "+c.samples[1].number).assertDoesNotExist()
                assertNull("Second preview must wait for a deliberate Play",clock())
                assertTrue("Switch saved the first preview's paused position",abs(StudyStore(ins.targetContext).position(shown)-paused/1000)<=1)
                snapshot("sibling:idle")
                note("independent sibling selected by its public class number; original checkpoint="+paused/1000+"s; second player absent")
            } else {
                val untouched=compareSystemBack("no-edit")
                if(!untouched) closeControl("no-edit:explicit-recovery")
                checkPaused()
                openOutline()
                readLocked()
                snapshot("edited:visible-control-before")
                closeControl("edited:visible-control-after")
                checkPaused()
                openOutline()
                readLocked()
                val edited=compareSystemBack("edited:ime-search")
                if(!edited) closeControl("edited:explicit-recovery")
                checkPaused()
                note("controls: no-edit="+untouched+" visible-close=true edited-search="+edited+
                    "; published "+modules.size+" modules/"+rows.size+" classes/"+free.size+" free links; locked row inert")
                assertTrue("Single hidden-IME system Back must finish the outline, with and without editing; untouched="+untouched+" edited="+edited,untouched && edited)
            }
        } finally {
            // finish() enqueues lifecycle work; draining the current message queue did not
            // guarantee our old classroom had finished its real onPause/onStop checkpoint.
            var owners=emptyList<Activity>()
            ins.runOnMainSync {
                val top=activity()
                owners=listOfNotNull(outline,top as? PublicPreviewOutlineActivity,
                    classroom,top as? ClassroomActivity).distinct()
                owners.filterNot { it.isDestroyed }.forEach { it.finish() }
            }
            assertTrue("Outline destinations must be destroyed before restoring the fixture",until(8000) {
                var destroyed=false
                ins.runOnMainSync {
                    destroyed=owners.all { it.isDestroyed && life.getLifecycleStageOf(it)==Stage.DESTROYED }
                }
                destroyed
            })
            // Preserve absence as well as value. CI also reads back these three exact
            // keys from disk after instrumentation exits, without printing the recent.
            val restore=prefs.edit()
            old.forEach { (key,before)->if(before.first) restore.putInt("seconds:"+key,before.second) else restore.remove("seconds:"+key) }
            if(recent==null) restore.remove("last-public") else restore.putString("last-public",recent)
            assertTrue(restore.commit())
            old.forEach { (key,before)->
                assertEquals(before.first,prefs.contains("seconds:"+key))
                if(before.first) assertEquals(before.second,prefs.getInt("seconds:"+key,-1))
            }
            assertEquals(recent,prefs.getString("last-public",null))
            note("fixture: "+owners.size+" destinations destroyed, two public bookmarks and recent restored")
        }
    }
}
