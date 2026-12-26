package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Anonymous public course catalog → native course header → native classroom → same course.
 * Verifies the real Activity and its URL, not a test-only launcher. Does not press Play or enroll. */
@RunWith(AndroidJUnit4::class)
class PublicCoursePrimaryPreviewDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun guestOpensTheAdvertisedFreeClassAndReturnsToItsCourse() {
        val course=courses.last()
        val tag="course-primary-free-preview"
        val doc=PublicCourseDetails.fetch(course.url)
        val priceLink=doc.select("main aside.course-aside > .price-card > a.free-demo[href]").single()
        val published=priceLink.absUrl("href")
        assertEquals(course,Student.preview(published))
        val matches=doc.select("main .course-main > p.enrolled-count > a.enrolled-count__free[href]")
        assertEquals(published,matches.single().absUrl("href"))
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"))
        ui.onNodeWithText("All courses").performClick()
        ui.waitUntil(35000){ui.onAllNodesWithTag("public-course-search").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithTag("public-course-search").performTextInput("উম্মুল")
        ui.onNodeWithTag("public-course-list").performScrollToNode(hasText("View details"))
        ui.onNodeWithText("View details").performClick()
        ui.waitUntil(35000){ui.onAllNodesWithTag("public-course-detail").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithTag("public-course-detail").performScrollToNode(hasTestTag(tag))
        ui.onNodeWithTag(tag).performClick()
        val ins=InstrumentationRegistry.getInstrumentation()
        var found:ClassroomActivity?=null
        try {
            ui.waitUntil(15000){ins.runOnMainSync {
                found=ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).filterIsInstance<ClassroomActivity>().singleOrNull()
            };found!=null}
            assertEquals(published,found!!.intent.getStringExtra(ClassroomActivity.URL))
        } finally { ins.runOnMainSync { found?.onBackPressedDispatcher?.onBackPressed() } }
        // ClassroomActivity is closing. No Compose root yet means "keep waiting", not a
        // passing assertion (or an exception before the course can become visible).
        ui.waitUntil(15000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()}
        ui.onNodeWithTag(tag).assertIsDisplayed()
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithTag("public-course-search").assertTextContains("উম্মুল")
    }
}
