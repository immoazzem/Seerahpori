package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

/** Synthetic controls for the native list, exact loader argument, and safe failure/Back states.
 * The real launcher and anonymous publisher are tested independently on the API 35 emulator. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UmmulCatalogRouteTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val url=Site.CATALOG+"/ummul-muminin-11"
    private val near=Site.ROOT+"/bundles/ummul-books"
    private val title="উম্মুল মুমিনিন : রাসূলুল্লাহ ﷺ এর ১১ স্ত্রীর জীবনী"
    private val reads=CopyOnWriteArrayList<String>()
    private val handoffs=CopyOnWriteArrayList<String>()

    private fun tag(t:String)=ui.onNodeWithTag(t)
    private fun awaitTag(t:String)=ui.waitUntil(15000) { ui.onAllNodesWithTag(t).fetchSemanticsNodes().isNotEmpty() }
    private fun launch(returned:(String)->PublicCourseDetail) {
        val items=listOf(PublicCourse(near,"উম্মুল মুমিনিন বই","","","","",true,"","Bundle summary"),
            PublicCourse(url,title,"","","","",false,"","Ordinary summary"))
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{handoffs.add(it)},{},{_,_->},{},
                loadPublicCourseList={ target -> check(target==Site.CATALOG); PublicCourseIndex(items,emptyList()) },
                loadPublicCourseDetail={ target -> reads.add(target); returned(target) })
        } }
        tag("home-list").performScrollToNode(hasText("All courses"));ui.onNodeWithText("All courses").performClick()
        awaitTag("public-course-search")
        val search=tag("public-course-search")
        search.performTextReplacement("উম্মুল");ui.onNodeWithText("2 results").assertExists()
        search.performTextReplacement(title);ui.onNodeWithText("1 results").assertExists()
        tag("public-course-list").performScrollToNode(hasTestTag("card-summary-ummul-muminin-11"))
        tag("card-summary-ummul-muminin-11").assertTextEquals("Ordinary summary")
        tag("card-summary-ummul-books").assertDoesNotExist()
        tag("public-course-list").performScrollToNode(hasText("View details"))
        ui.onNodeWithText("View details").performClick()
    }
    private fun returned() {
        ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() };awaitTag("public-course-search")
        tag("public-course-search").assertTextContains(title)
        ui.onNodeWithText("1 results").assertExists()
        assertEquals(listOf(url),reads.toList());assertTrue(handoffs.isEmpty())
    }
    @Test fun fullTitleSelectsTheOrdinaryUrlNotTheRelatedBundleAndBackKeepsTheQuery() {
        launch { u -> PublicCourseDetails.parse(u,Jsoup.parse(
            "<head><link rel='canonical' href='"+url+"'></head><main><h1 class='course-head__title'>"+title+"</h1></main>",u)) }
        awaitTag("public-course-detail")
        ui.onNode(hasText(title) and hasAnyAncestor(hasTestTag("public-course-detail"))).assertExists()
        returned()
    }
    @Test fun failedSelectedDetailHasItsOwnErrorAndBackDoesNotEmitAnotherDetailRequest() {
        launch { throw IOException("synthetic guest connection failure") }
        ui.waitUntil(15000) { ui.onAllNodesWithText("Couldn’t load this page").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Course details").assertExists();ui.onNodeWithText("Retry").assertExists()
        tag("public-course-detail").assertDoesNotExist();tag("public-course-list").assertDoesNotExist()
        returned()
    }
    @Test fun successfulButWrongReturnedUrlDoesNotRenderThatOtherCourse() {
        launch { PublicCourseDetail(near,"Wrong returned item",true) }
        ui.waitUntil(15000) { reads.size==1 && ui.onAllNodes(SemanticsMatcher.keyIsDefined(
            androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo)).fetchSemanticsNodes().isEmpty() }
        ui.waitForIdle()
        ui.onNodeWithText("Course details").assertExists()
        tag("public-course-detail").assertDoesNotExist();ui.onNodeWithText("Wrong returned item").assertDoesNotExist()
        ui.onNodeWithText("Couldn’t load this page").assertDoesNotExist()
        returned()
    }
}
