package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.util.concurrent.CopyOnWriteArrayList
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CatalogOutlineFinderScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun fromHomeFindALockedClassAndFilterThePublicOutlineWithoutOpeningIt() {
        val course=courses.first()
        val events=CopyOnWriteArrayList<String>()
        val detailReads=CopyOnWriteArrayList<String>()
        val contents="""<main><h1 class="course-head__title">Sample course</h1>
        <details class="curriculum__module"><summary class="curriculum__title">Sample module</summary><ol>
        <li class="curriculum__lesson is-free"><span class="curriculum__lesson-no">২.১</span>
        <span class="curriculum__lesson-title">Public sample</span>
        <a class="curriculum__watch" href="${course.preview(course.samples.first())}">Watch</a></li>
        <li class="curriculum__lesson"><span class="curriculum__lesson-no">২.১০</span>
        <span class="curriculum__lesson-title">Locked reference</span></li></ol></details></main>"""
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{events.add(it)},{},{_,_->},{},
                loadPublicCourseList={u->check(u==Site.CATALOG);PublicCourseIndex(listOf(
                    PublicCourse(course.url,"Sample course","","","","",false,"")),emptyList())},
                loadPublicCourseDetail={u->check(u==course.url);detailReads.add(u)
                    PublicCourseDetails.parse(u,Jsoup.parse(contents,u))})
        } }
        fun tag(s:String)=ui.onNodeWithTag(s)
        fun waitTag(s:String)=ui.waitUntil(15000){ui.onAllNodesWithTag(s).fetchSemanticsNodes().isNotEmpty()}
        fun scroll(t:String)=tag("public-course-detail").performScrollToNode(hasTestTag(t))
        tag("home-list").performScrollToNode(hasText("All courses"));ui.onNodeWithText("All courses").performClick()
        waitTag("public-course-search")
        tag("public-course-search").performTextInput("Sample")
        ui.onNodeWithText("View details").performClick();waitTag("public-course-detail")
        scroll("catalog-outline-query");tag("catalog-outline-query").performTextInput("2.10")
        scroll("course-lesson:২.১০");tag("course-lesson:২.১০").assertTextContains("Locked reference",substring=true)
        ui.onNodeWithText("Outline only").assertExists();ui.onNodeWithText("Watch free lesson").assertDoesNotExist()
        scroll("catalog-outline-free");tag("catalog-outline-free").performClick()
        scroll("catalog-outline-empty");tag("catalog-outline-empty").assertExists()
        scroll("catalog-outline-query");tag("catalog-outline-query").performTextReplacement("Public")
        scroll("course-lesson:২.১");tag("course-lesson:২.১").assertTextContains("Public sample",substring=true)
        ui.onNodeWithText("Watch free lesson").assertExists();tag("course-lesson:২.১০").assertDoesNotExist()
        // Use the visible native Back control, not the Android IME Back action.
        ui.onNodeWithContentDescription("Back").performClick();waitTag("public-course-search")
        tag("public-course-search").assertTextContains("Sample")
        ui.runOnIdle { assertEquals(listOf(course.url),detailReads.toList());assertTrue(events.isEmpty()) }
    }
}
