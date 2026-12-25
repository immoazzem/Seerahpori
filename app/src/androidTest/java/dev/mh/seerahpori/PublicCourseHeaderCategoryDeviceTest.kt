package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Public HTML only, independent of native routing: actual guest detail → filtered catalog → Back. */
@RunWith(AndroidJUnit4::class)
class PublicCourseHeaderCategoryDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun publicCourseOpensItsPublishedCategoryAndRestoresOriginalSearch(){
        val root=PublicCourseCategories.load(Site.CATALOG)
        val ordinary=root.items.filterNot{it.bundle};assertTrue(ordinary.isNotEmpty())
        val source=courses.last().url
        var target:String?=null;var mapped=0
        for(course in ordinary){
            val header=PublicCourseDetails.fetch(course.url).select("main .course-main > header.course-head > a.course-head__category[href]")
            if(header.isEmpty())continue
            val url=header.single().absUrl("href");val name=header.single().text()
            assertEquals(name,root.filters.single{it.url==url}.title)
            val dest=PublicCourseCategories.load(url)
            assertEquals(1,dest.items.count{!it.bundle && it.url==course.url})
            if(course.url==source)target=url
            mapped++
        }
        val published=checkNotNull(target){"The tracked public course no longer advertises its category"}
        fun await(t:String)=ui.waitUntil(35000){ui.onAllNodesWithTag(t).fetchSemanticsNodes().isNotEmpty()}
        fun back()=ui.activityRule.scenario.onActivity{it.onBackPressedDispatcher.onBackPressed()}
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"));ui.onNodeWithText("All courses").performClick()
        await("public-course-search");ui.onNodeWithTag("public-course-search").performTextInput("উম্মুল")
        ui.onNodeWithTag("public-course-list").performScrollToNode(hasText("View details"))
        ui.onNodeWithText("View details").performClick();await("public-course-detail")
        ui.onNodeWithTag("course-header-category").assertExists().performClick()
        await("public-course-list");val chip="course-filter-"+published.substringAfter("category=")
        ui.onNodeWithTag("course-category-nav").performScrollToNode(hasTestTag(chip))
        ui.onNodeWithTag(chip).assertIsSelected()
        val title=root.items.single{it.url==source}.title
        ui.onNodeWithTag("public-course-list").performScrollToNode(hasText(title));ui.onNodeWithText(title).assertExists()
        back();await("public-course-detail");ui.onNodeWithTag("course-header-category").assertExists()
        back();await("public-course-search");ui.onNodeWithTag("public-course-search").assertTextContains("উম্মুল")
        InstrumentationRegistry.getInstrumentation().sendStatus(2,android.os.Bundle().apply {
            putString("stream","Public category headers: $mapped / ${ordinary.size} ordinary courses advertise a verified category. Native round trip passed.\n")
        })
    }
}
