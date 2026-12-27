package dev.mh.seerahpori

import android.app.Activity
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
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

/** Ordinary Home, genuine guest class, real SDK position, independently read first-party details. */
@RunWith(AndroidJUnit4::class)
class PublicPreviewCourseDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val ins get()=InstrumentationRegistry.getInstrumentation()
    private fun <T> main(f:()->T):T {
        val task=java.util.concurrent.FutureTask(java.util.concurrent.Callable { f() })
        ins.runOnMainSync(task)
        return task.get()
    }
    private fun front()=ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).singleOrNull()
    private fun findPlayer(v:View):BunnyStreamPlayer? {
        if(v is BunnyStreamPlayer) return v
        if(v is ViewGroup) for(i in 0 until v.childCount) findPlayer(v.getChildAt(i))?.let { return it }
        return null
    }
    private fun awaitTag(tag:String,ms:Long=45000)=ui.waitUntil(ms) {
        ui.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()
    }
    private fun note(s:String)=ins.sendStatus(2,Bundle().apply { putString("stream","PREVIEW-DETAILS "+s+"\n") })
    @Test fun readsOwnPublishedCourseAndBackReturnsToTheSamePausedDecoder() {
        val store=ins.targetContext.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        assertTrue("Disposable upgrade seed required",store.getBoolean("upgradeTest",false))
        val course=courses.first()
        val preview=course.preview(course.samples[1])
        val old=store.all.filterKeys { it=="seconds:"+preview || it=="last-public" }
        val source=Student.fetch(preview)
        val linked=source.select("main a[href]").single { it.text()=="কোর্সের বিস্তারিত দেখুন" }.absUrl("href")
        assertEquals(course.url,linked)
        val catalog=PublicCourseCategories.load(Site.CATALOG)
        val listed=catalog.items.single { !it.bundle && it.url==linked }
        val doc=PublicCourseDetails.fetch(linked)
        val title=doc.select(".course-head__title").single().text()
        val intro=doc.select("header.course-head > p.course-head__desc").first()!!.text()
        val teacher=doc.select(".instructor__name").first()!!.text()
        val payment=doc.select("main > .course-layout > aside.course-aside > .price-card > .enroll > p.enroll__note").single().ownText()
        assertEquals(title,listed.title)
        assertEquals(1,doc.select("li.curriculum__lesson.is-free a.curriculum__watch[href]").count { it.absUrl("href")==preview })
        var classroom:ClassroomActivity?=null
        var details:Activity?=null
        try {
            ui.onNodeWithTag("home-list").performScrollToNode(hasTestTag("course-0"))
            ui.onNodeWithTag("course-0").performClick()
            ui.onNodeWithTag("lesson-1").performScrollTo().performClick()
            awaitTag("start-android-video")
            ui.onNodeWithTag("start-android-video").performClick()
            awaitTag("preview-course-outline")
            classroom=main { front() as? ClassroomActivity }
            val cls=requireNotNull(classroom)
            ui.waitUntil(55000) { main { findPlayer(cls.window.decorView)?.let { it.isPlaying() && it.getCurrentPosition()>3000 }==true } }
            val player=main { requireNotNull(findPlayer(cls.window.decorView)) }
            val departing=main { player.getCurrentPosition() }
            note("confirmed actual guest player is advancing; checking separate course details control")
            ui.onNodeWithTag("preview-course-details").assertExists().assertIsDisplayed().performTouchInput { click() }
            ui.waitUntil(6500) { main { front()?.let { it!==cls && it.javaClass.simpleName=="PublicPreviewCourseActivity" && it.hasWindowFocus() }==true } }
            details=main { front() }
            val entered=main { assertFalse("Underlying SDK must already be paused",player.isPlaying());player.getCurrentPosition() }
            assertTrue("Paused position must belong to the playing sample",entered>=departing-300 && entered>2500)
            awaitTag("public-course-detail",50000)
            ui.onNodeWithTag("course-introduction").assertDoesNotExist()
            ui.onNodeWithTag("course-primary-free-preview").assertDoesNotExist()
            val page=ui.onNodeWithTag("public-course-detail")
            page.performScrollToNode(hasText(title))
            ui.onNode(hasText(title) and hasAnyAncestor(hasTestTag("public-course-detail"))).assertIsDisplayed()
            page.performScrollToNode(hasText(intro))
            page.performScrollToNode(hasText("Instructor · "+teacher))
            page.performScrollToNode(hasTestTag("course-payment-notice"))
            ui.onNodeWithTag("course-payment-notice").assertIsDisplayed().assertTextEquals(payment)
            val before=main { assertFalse(player.isPlaying());player.getCurrentPosition() }
            assertTrue("The underlying clock advanced while reading",abs(before-entered)<300)
            assertTrue("Details must own the next Back",main { front()===details && details!!.hasWindowFocus() })
            assertTrue(ins.uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
            ui.waitUntil(10000) { main { details!!.isDestroyed && front()===cls && cls.hasWindowFocus() } }
            awaitTag("preview-course-details")
            SystemClock.sleep(1000)
            val after=main { assertSame(player,findPlayer(cls.window.decorView));assertFalse(player.isPlaying());player.getCurrentPosition() }
            assertTrue("Native course reading must not advance the lesson",abs(after-before)<600)
            ui.onNodeWithTag("play-pause").performClick()
            ui.waitUntil(12000) { main { player.isPlaying() && player.getCurrentPosition()>after+900 } }
            note("published course/overview/instructor/payment notice matched; same decoder at departure/entry/read/return "+departing+"/"+entered+"/"+before+"/"+after+" ms; explicit Play advanced")
        } finally {
            val owned=main {
                listOfNotNull(details,classroom,front()?.takeUnless { it is MainActivity }).distinct()
                    .also { list -> list.filterNot { it.isDestroyed }.forEach { it.finish() } }
            }
            ui.waitUntil(10000) { main { owned.all { it.isDestroyed } } }
            val edit=store.edit().remove("seconds:"+preview).remove("last-public")
            old.forEach { (k,v)->when(v){ is String->edit.putString(k,v);is Int->edit.putInt(k,v) } }
            assertTrue(edit.commit())
        }
    }
}
