package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Real public course overview → explicitly start the native SDK → decoded moving picture → course → catalog.
 * No sign-in, account writes, raw media URLs, stream requests outside the provider SDK, or media files. */
@RunWith(AndroidJUnit4::class)
class PublicCourseIntroductionDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun anonymousIntroIsDistinctFromThePublishedFreeClassAndPlaysNatively() {
        fun reached(stage:String)=InstrumentationRegistry.getInstrumentation().sendStatus(2,android.os.Bundle().apply {
            putString("stream","Public introduction stage: "+stage+"\n")
        })
        val courses=PublicCourseCategories.load(Site.CATALOG).items.filterNot { it.bundle }
        val source=dev.mh.seerahpori.courses.last().url
        assertTrue(courses.any { it.url==source })
        var published=0
        for(course in courses) {
            val doc=PublicCourseDetails.fetch(course.url)
            val frame=doc.select("main > .container.course-layout > .course-main > .course-media.course-media--video > iframe[src]")
            val result=PublicCourseDetails.parse(course.url,doc)
            if(frame.isNotEmpty()) {
                assertEquals(1,frame.size);assertEquals(result.title,frame.single().attr("title"))
                assertNotNull("Published overview not recognized for "+course.url,result.introduction);published++
            }
        }
        fun tag(s:String)=ui.onNodeWithTag(s)
        fun await(s:String,ms:Long=35000)=ui.waitUntil(ms){ui.onAllNodesWithTag(s).fetchSemanticsNodes().isNotEmpty()}
        reached("three-page comparison complete; entering catalog")
        tag("home-list").performScrollToNode(hasText("All courses"));ui.onNodeWithText("All courses").performClick()
        await("public-course-search");tag("public-course-search").performTextInput("উম্মুল")
        tag("public-course-list").performScrollToNode(hasText("View details"));ui.onNodeWithText("View details").performClick()
        await("public-course-detail");tag("course-primary-free-preview").assertExists()
        reached("ordinary course and distinct free shortcut visible; opening introduction")
        tag("course-introduction").performClick();tag("course-intro-native-surface").assertDoesNotExist()
        reached("introduction dialog visible; starting SDK")
        tag("course-intro-play").performClick();await("course-intro-playing",80000)
        reached("decoded picture and advancing clock; closing introduction")
        tag("course-intro-close").performClick();await("public-course-detail")
        tag("course-primary-free-preview").assertExists();tag("course-intro-native-surface").assertDoesNotExist()
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        await("public-course-search");tag("public-course-search").assertTextContains("উম্মুল")
        InstrumentationRegistry.getInstrumentation().sendStatus(2,android.os.Bundle().apply {
            putString("stream","Published introductions: $published / "+courses.size+
                " ordinary courses. Guest introduction showed picture, duration and advancing native position; search preserved.\n")
        })
    }
}
