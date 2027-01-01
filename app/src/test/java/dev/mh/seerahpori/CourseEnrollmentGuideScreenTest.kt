package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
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
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CourseEnrollmentGuideScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun guestChecksAccessBeforeEnrollmentWithoutEnteringAnything() {
        val f=AccessGuideFixture;val page=AtomicReference(f.prep);val source=AtomicReference(f.html)
        val reads=AtomicInteger();val parentReads=AtomicInteger();val external=AtomicInteger()
        ui.setContent { StudyTheme(true) {
            CompositionLocalProvider(LocalEnrollmentGuidePage provides { c ->
                check(c.url==f.url);reads.incrementAndGet();Jsoup.parse(page.get(),f.url+"/checkout")
            }) {
                Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.incrementAndGet()},{},{_,_->},{},
                    loadPublicCourseList={u->check(u==Site.CATALOG);PublicCourseIndex(listOf(
                        PublicCourse(f.url,f.title,"","","","",false,"")),emptyList())},
                    loadPublicCourseDetail={u->check(u==f.url);parentReads.incrementAndGet();f.detail(source.get())})
            }
        } }
        fun wait(m:SemanticsMatcher)=ui.waitUntil(20000) { ui.onAllNodes(m).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
        fun open(){ ui.onNodeWithTag("public-course-detail").performScrollToNode(hasTestTag("course-access-guide"))
            ui.onNodeWithTag("course-access-guide").performClick() }
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"));ui.onNodeWithText("All courses").performClick()
        wait(hasTestTag("public-course-search"));ui.onNodeWithTag("public-course-search").performTextInput("Test")
        ui.onNodeWithText("View details").performClick();wait(hasTestTag("public-course-detail"))
        assertEquals(0,reads.get());open()
        val overseas="Outside Bangladesh, the publisher asks you to provide your email and use it to sign in."
        val absent="The current instructions for this course could not be verified."
        wait(hasText(overseas));ui.onNodeWithText("Use your mobile number to sign in later.",substring=true).assertExists()
        ui.onAllNodes(hasSetTextAction()).assertCountEquals(0);ui.onNodeWithText("Close").performClick()
        page.set(f.prep.replace(CourseEnrollmentGuide.abroad,"Changed"));open();wait(hasText(absent))
        ui.onNodeWithText(overseas).assertDoesNotExist();ui.onNodeWithText("Close").performClick()
        source.set(f.html.replace(f.link,""));open();wait(hasText(absent));assertEquals(2,reads.get())
        ui.onNodeWithText("Close").performClick();ui.onNodeWithContentDescription("Back").performClick()
        wait(hasTestTag("public-course-search"));ui.onNodeWithTag("public-course-search").assertTextContains("Test")
        ui.onNodeWithContentDescription("Back").performClick();wait(hasTestTag("home-list"))
        assertEquals(4,parentReads.get());assertEquals(0,external.get())
        println("ACCESSQA guest home/catalog/course fee/guide/back; 4 parent reads, 2 preparation reads, 0 external actions")
    }
}
