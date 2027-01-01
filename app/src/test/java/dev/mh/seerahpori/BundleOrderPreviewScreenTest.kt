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
class BundleOrderPreviewScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun guestSeesOnlyMatchedCurrentAmountsAndCanReturnToSearch() {
        val f=BundleOrderFixture;val page=AtomicReference(f.page);val source=AtomicReference(f.parent)
        val reads=AtomicInteger();val parents=AtomicInteger();val external=AtomicInteger()
        ui.setContent { StudyTheme(true) {
            CompositionLocalProvider(LocalBundleOrderPage provides { c ->
                check(c.url==f.url);reads.incrementAndGet();Jsoup.parse(page.get(),f.url+"/checkout")
            }) {
                Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.incrementAndGet()},{},{_,_->},{},
                    loadPublicCourseList={u->check(u==Site.CATALOG);PublicCourseIndex(listOf(
                        PublicCourse(f.url,f.title,"","","","",true,"")),emptyList())},
                    loadPublicCourseDetail={u->check(u==f.url);parents.incrementAndGet();f.detail(source.get())})
            }
        } }
        fun wait(m:SemanticsMatcher)=ui.waitUntil(20000) { ui.onAllNodes(m).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
        fun open(){ ui.onNodeWithTag("public-course-detail").performScrollToNode(hasTestTag("bundle-order-summary"))
            ui.onNodeWithTag("bundle-order-summary").performClick() }
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"));ui.onNodeWithText("All courses").performClick()
        wait(hasTestTag("public-course-search"));ui.onNodeWithTag("public-course-search").performTextInput("Sample")
        ui.onNodeWithText("View details").performClick();wait(hasTestTag("public-course-detail"))
        assertEquals(0,reads.get());open()
        val total="Published total: ৳৫০০";val unavailable="The current amounts could not be verified."
        wait(hasText(total));ui.onNodeWithText("Bundle price: ৳৪,৫০০").assertExists()
        ui.onNodeWithText("Discount: -৳৪,০০০").assertExists();ui.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        ui.onNodeWithText("Close").performClick()
        page.set(f.page.replace("৳৫০০","৳৬০০"));open();wait(hasText(unavailable))
        ui.onNodeWithText(total).assertDoesNotExist();ui.onNodeWithText("Close").performClick()
        source.set(f.parent.replace(f.action,""));open();wait(hasText(unavailable));ui.onNodeWithText(total).assertDoesNotExist()
        assertEquals(2,reads.get());ui.onNodeWithText("Close").performClick()
        ui.onNodeWithContentDescription("Back").performClick();wait(hasTestTag("public-course-search"))
        ui.onNodeWithTag("public-course-search").assertTextContains("Sample")
        ui.onNodeWithContentDescription("Back").performClick();wait(hasTestTag("home-list"))
        assertEquals(4,parents.get());assertEquals(0,external.get())
        println("BUNDLEQA guest shell, 4 bundle reads, 2 summary reads, 0 external actions, changed total and withdrawn action rejected")
    }
}
