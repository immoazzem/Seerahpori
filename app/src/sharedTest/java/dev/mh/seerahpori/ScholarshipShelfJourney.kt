package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*

/** Real guest Home and scholarship screens. Only the anonymous shelf responses are controlled. */
internal fun ComposeContentTestRule.checkScholarshipStepReplacement() {
    val mode=AtomicReference("listed")
    val reads=AtomicInteger()
    val external=AtomicInteger()
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.incrementAndGet()},{},{_,_->},{},
            loadDiscovery={ route ->
                require(route==Site.SCHOLARSHIP || route==Site.SCHOLARSHIP_APPLY)
                PublicDiscovery.parse(route,ScholarshipShelfFixture.page(route,mode.get())).also { reads.incrementAndGet() }
            })
    } }
    fun list()=onNodeWithTag("public-discovery-list")
    fun waitFor(n:Int) = waitUntil(20000) {
        reads.get()==n && onAllNodesWithTag("public-discovery-list").fetchSemanticsNodes(atLeastOneRootRequired=false).size==1
    }
    fun point(kind:String,i:Int,line:String) {
        val tag="sch-process-"+kind+"-"+i
        list().performScrollToNode(hasTestTag(tag));onNodeWithTag(tag).assertTextEquals(line)
    }
    fun refresh(next:String,n:Int) {
        mode.set(next);onNodeWithContentDescription("Refresh").assertIsDisplayed().performClick();waitFor(n)
    }
    fun noSteps() {
        // With these short synthetic rows the shelf fits after scrolling to its header.
        list().performScrollToIndex(0)
        onNodeWithText("Scholarship shelf").assertExists()
        onNodeWithText("How applying for a scholarship works").assertDoesNotExist()
        onNodeWithTag("sch-process-receive-0").assertDoesNotExist()
        list().performScrollToNode(hasText("Synthetic selection notice"))
        onNodeWithText("Synthetic selection notice").assertExists()
        list().performScrollToNode(hasText("Sample course"));onNodeWithText("Sample course").assertExists()
    }
    onNodeWithTag("home-list").performScrollToNode(hasText("Scholarships"));onNodeWithText("Scholarships").performClick()
    waitFor(1);point("give",1,"২. Set the example count")
    onNodeWithText("Receive").performClick();waitFor(2)
    point("receive",2,"৩. If accepted, await the sample notice");onNodeWithTag("sch-process-give-1").assertDoesNotExist()
    refresh("withdrawn",3);noSteps()
    refresh("mixed",4);noSteps()
    refresh("duplicate",5);noSteps()
    refresh("elsewhere",6);noSteps()
    refresh("revised",7)
    point("receive",0,"১. Read the revised instructions");point("receive",1,"২. Check the revised terms")
    onNodeWithTag("sch-process-receive-2").assertDoesNotExist()
    onNodeWithText("৩. If accepted, await the sample notice").assertDoesNotExist()
    onAllNodes(hasSetTextAction()).assertCountEquals(0)
    mode.set("listed");onNodeWithText("Give").performClick();waitFor(8)
    point("give",2,"৩. The publisher checks the sample")
    onNodeWithContentDescription("Back").performClick()
    waitUntil(8000) { onAllNodesWithTag("home-list").fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
    runOnIdle { assertEquals(8,reads.get());assertEquals(0,external.get()) }
}
