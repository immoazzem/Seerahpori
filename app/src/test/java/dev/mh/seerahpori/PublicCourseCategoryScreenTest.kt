package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PublicCourseCategoryScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val all=Site.CATALOG
    private val a=all+"?category=category-a1b2c3"
    private val z=all+"?category=category-00abcd"
    private val detail=all+"/from-category"
    private fun card(url:String,title:String)=PublicCourse(url,title,"","৳40","","",false,"")
    private val filters=listOf(PublicCourseFilter(all,"All",1),PublicCourseFilter(a,"History",1),PublicCourseFilter(z,"Empty",0))
    private val reads=CopyOnWriteArrayList<String>()
    private val external=mutableListOf<String>()
    private var closed=0
    private fun tag(text:String)=ui.onNodeWithTag(text)
    private fun awaitText(text:String)=ui.waitUntil(15000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun open()=ui.setContent { StudyTheme(true) {
        PublicCourseCatalog({closed++},{external.add(it)},{ url ->
            reads.add(url)
            PublicCourseIndex(when(url) {
                all -> listOf(card(all+"/root","Root course"))
                a -> listOf(card(detail,"Only on category"))
                z -> emptyList()
                else -> error("Unexpected URL")
            },filters)
        },{url -> assertEquals(detail,url); PublicCourseDetail(url,"Only on category",false,instructors=listOf(PublicInstructor("Fixture instructor")))})
    } }
    @Test fun serverCategoryIsReadAndDetailBackReturnsToThatCategoryThenTheOriginalAllSearch() {
        open(); awaitText("Root course")
        tag("public-course-search").performTextInput("Root")
        tag("course-filter-category-a1b2c3").performClick(); awaitText("Only on category")
        ui.onNodeWithText("Root course").assertDoesNotExist()
        ui.onNodeWithText("View details").performClick(); awaitText("Instructor · Fixture instructor")
        ui.onNodeWithContentDescription("Back").performClick(); awaitText("Only on category")
        tag("course-filter-category-a1b2c3").assertIsSelected()
        ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
        awaitText("Root course"); tag("public-course-search").assertTextContains("Root")
        ui.runOnIdle { assertTrue(a in reads); assertTrue(external.isEmpty()); assertEquals(0,closed) }
    }
    @Test fun publishedEmptyCategoryIsDistinctFromSearchWithoutMatchesAndBackWorks() {
        open(); awaitText("Root course")
        tag("public-course-search").performTextInput("unmatched")
        awaitText("No matching courses")
        tag("course-filter-category-00abcd").performClick()
        awaitText("The site lists no courses in this category")
        ui.onNodeWithText("No matching courses").assertDoesNotExist()
        ui.onNodeWithContentDescription("Back").performClick(); awaitText("No matching courses")
        ui.runOnIdle { assertTrue(z in reads); assertTrue(external.isEmpty()); assertEquals(0,closed) }
    }
}

