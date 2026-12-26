package dev.mh.seerahpori

import android.app.Activity
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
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
    private data class SampleClock(val view:BunnyStreamPlayer,val millis:Long,val playing:Boolean)
    private fun clock():SampleClock? {
        var value:SampleClock?=null
        ins.runOnMainSync{(activity() as? ClassroomActivity)?.window?.decorView?.let(::player)?.let {
            value=SampleClock(it,it.getCurrentPosition(),it.isPlaying())
        }}
        return value
    }
    private fun awaitTag(t:String,ms:Long=18000) {
        ui.waitUntil(ms){ui.onAllNodesWithTag(t).fetchSemanticsNodes().isNotEmpty()}
    }
    @Test fun guestReadsTheWholePublishedCourseAndSwitchesOnlyToAnotherFreePreview() {
        val c=courses.first()
        val shown=c.preview(c.samples[1])
        val sibling=c.preview(c.samples.first())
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
            lockedRow.assertExists().assertHasNoClickAction()
            ui.onAllNodesWithTag("outline-play:"+sibling).assertCountEquals(0)
            ins.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            ui.waitUntil(8000){ui.onAllNodesWithTag("preview-outline-search").fetchSemanticsNodes().isEmpty()}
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
            ins.runOnMainSync { (activity() as? ClassroomActivity)?.finish() }
        }
    }
}
