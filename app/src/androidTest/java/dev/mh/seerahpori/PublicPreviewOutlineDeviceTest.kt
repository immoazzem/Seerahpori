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
        ui.waitUntil(ms){ui.onAllNodesWithTag(t).fetchSemanticsNodes().isNotEmpty()}
    }
    private data class WindowState(val outlineFocused:Boolean,val ime:Boolean)
    private fun windowState():WindowState {
        var state=WindowState(false,false)
        ins.runOnMainSync {
            val a=classroom ?: return@runOnMainSync
            val top=WindowInspector.getGlobalWindowViews().lastOrNull{it.isAttachedToWindow && it.hasWindowFocus()} ?: return@runOnMainSync
            state=WindowState(top!==a.window.decorView,top.rootWindowInsets?.isVisible(WindowInsets.Type.ime())==true)
        }
        return state
    }
    private fun systemBackToLesson() {
        // On a real phone Back goes to the IME first if it is still open. Do not send a
        // second Back to the classroom or guess from hasFocus on the search text field.
        fun present()=ui.onAllNodesWithTag("preview-outline-search").fetchSemanticsNodes().isNotEmpty()
        ui.waitUntil(10000){windowState().outlineFocused}
        if(windowState().ime) {
            assertTrue("Android did not accept keyboard Back",ins.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
            ui.waitUntil(10000){!present() || !windowState().ime}
        }
        if(present()) {
            ui.waitUntil(10000){windowState()==WindowState(true,false)}
            assertTrue("Android did not accept outline Back",ins.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
        }
        ui.waitUntil(10000){!present()}
    }
    @Test fun guestReadsTheWholePublishedCourseAndSwitchesOnlyToAnotherFreePreview() {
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
            ui.onNodeWithTag("preview-course-outline").assertExists().performClick()
            awaitTag("preview-outline-search",35000)
            ui.waitUntil(5000){clock()?.playing==false}
            val paused=clock()!!.millis
            assertTrue("Classroom remains attached",clock()!!.view===initialPlayer)
            val total=modules.size.toString()+" modules · "+rows.size+" classes"
            ui.onNodeWithText(total).assertExists()
            ui.onNodeWithTag("preview-outline-search").performTextInput(lockedName)
            ui.onNodeWithTag("preview-outline-search").performImeAction()
            val lockedRow=ui.onNode(hasTestTag("outline-reference") and hasAnyDescendant(hasText(lockedName)),useUnmergedTree=true)
            lockedRow.assertExists().assertHasNoClickAction().assert(!hasAnyDescendant(hasClickAction()))
            ui.onAllNodesWithTag("outline-play:"+sibling).assertCountEquals(0)
            systemBackToLesson()
            awaitTag("preview-course-outline")
            val after=clock()!!
            assertSame(initialPlayer,after.view);assertFalse(after.playing)
            assertTrue("No progress underneath the outline",abs(after.millis-paused)<700)
            ui.onNodeWithTag("preview-course-outline").performClick()
            awaitTag("preview-outline-search",35000)
            ui.onNodeWithTag("preview-outline-search").performTextInput(siblingNumber)
            ui.onNodeWithTag("preview-outline-search").performImeAction()
            val choice=hasTestTag("outline-play:"+sibling)
            ui.onNodeWithTag("preview-outline-rows").performScrollToNode(choice)
            ui.onNode(choice).performClick()
            awaitTag("start-android-video",50000)
            assertTrue(ui.onAllNodesWithText(c.samples.first().en).fetchSemanticsNodes().isNotEmpty())
            ui.onNodeWithText("Free lesson "+c.samples.first().number).assertExists()
            ui.onNodeWithText("Free lesson "+c.samples[1].number).assertDoesNotExist()
            assertNull("Second preview must wait for a deliberate Play",clock())
            assertTrue("Switch saved the original preview's paused position",abs(StudyStore(ins.targetContext).position(shown)-paused/1000)<=1)
            ins.sendStatus(2,Bundle().apply{putString("stream","Public guest outline: "+modules.size+" modules, "+rows.size+" classes, "+free.size+" visible free links; enrollment-only title was inert; same decoder paused on Back; sibling opened idle.\n")})
        } finally {
            ins.runOnMainSync {
                (activity() as? PublicPreviewOutlineActivity)?.finish()
                classroom?.takeUnless{it.isDestroyed}?.finish()
            }
            ins.waitForIdleSync()
            // Leave both disposable public markers as found: the independent playback
            // regression later in the same emulator is entitled to a pristine marker.
            val restore=prefs.edit()
            old.forEach { (key,before)->if(before.first) restore.putInt("seconds:"+key,before.second) else restore.remove("seconds:"+key) }
            if(recent==null) restore.remove("last-public") else restore.putString("last-public",recent)
            assertTrue(restore.commit())
        }
    }
}
