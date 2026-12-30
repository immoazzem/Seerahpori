package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*

/** Real guest Home and scholarship screens. Only the anonymous shelf responses are controlled. */
internal fun ComposeContentTestRule.checkScholarshipStepReplacement() {
    val mode=AtomicReference("listed")
    val starts=AtomicInteger()
    val reads=AtomicInteger()
    val lastLoad=AtomicReference("none")
    val external=AtomicInteger()
    var phase="setup"
    var lastRootCount=-1 // -1 means the original short-circuit predicate has not inspected roots.
    fun mark(label:String) { phase=label }
    fun state()="phase="+phase+" starts="+starts.get()+" reads="+reads.get()+" lastLoad="+lastLoad.get()+
        " rootCount="+lastRootCount+" mode="+mode.get()+" external="+external.get()
    try {
        mark("mount")
        setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.incrementAndGet()},{},{_,_->},{},
                loadDiscovery={ route ->
                    require(route==Site.SCHOLARSHIP || route==Site.SCHOLARSHIP_APPLY)
                    val name=if(route==Site.SCHOLARSHIP) "give" else "receive"
                    val observed=mode.get()
                    starts.incrementAndGet();lastLoad.set(name+"-"+observed+"-started")
                    try {
                        PublicDiscovery.parse(route,ScholarshipShelfFixture.page(route,observed)).also {
                            reads.incrementAndGet();lastLoad.set(name+"-"+observed+"-parsed")
                        }
                    } catch(t:Throwable) { lastLoad.set(name+"-"+observed+"-"+t.javaClass.simpleName);throw t }
                })
        } }
        fun list()=onNodeWithTag("public-discovery-list")
        fun waitFor(n:Int) {
            mark("wait-catalog-"+n);lastRootCount=-1
            // Preserve the original predicate order, exact-read requirement, and timeout.
            // Diagnostics do not perform an additional UI query or give the test another attempt.
            waitUntil(20000) {
                reads.get()==n && onAllNodesWithTag("public-discovery-list").fetchSemanticsNodes(atLeastOneRootRequired=false)
                    .size.also { lastRootCount=it }==1
            }
        }
        fun point(kind:String,i:Int,line:String) {
            val tag="sch-process-"+kind+"-"+i
            mark("scroll-"+tag);list().performScrollToNode(hasTestTag(tag))
            mark("text-"+tag);onNodeWithTag(tag).assertTextEquals(line)
        }
        fun refresh(next:String,n:Int) {
            mode.set(next);mark("tap-refresh-"+n);onNodeWithContentDescription("Refresh").assertIsDisplayed().performClick();waitFor(n)
        }
        fun noSteps() {
            mark("withdrawn-scroll-top");list().performScrollToIndex(0)
            mark("withdrawn-shelf-header");onNodeWithText("Scholarship shelf").assertExists()
            mark("withdrawn-no-title");onNodeWithText("How applying for a scholarship works").assertDoesNotExist()
            mark("withdrawn-no-step");onNodeWithTag("sch-process-receive-0").assertDoesNotExist()
            mark("withdrawn-scroll-notice");list().performScrollToNode(hasText("Synthetic selection notice"))
            mark("withdrawn-notice");onNodeWithText("Synthetic selection notice").assertExists()
            mark("withdrawn-scroll-course");list().performScrollToNode(hasText("Sample course"))
            mark("withdrawn-course");onNodeWithText("Sample course").assertExists()
        }
        mark("home-scroll");onNodeWithTag("home-list").performScrollToNode(hasText("Scholarships"))
        mark("home-open");onNodeWithText("Scholarships").performClick()
        waitFor(1);point("give",1,"২. Set the example count")
        mark("tap-receive");onNodeWithText("Receive").performClick();waitFor(2)
        point("receive",2,"৩. If accepted, await the sample notice")
        mark("no-give-on-receive");onNodeWithTag("sch-process-give-1").assertDoesNotExist()
        refresh("withdrawn",3);noSteps()
        refresh("mixed",4);noSteps()
        refresh("duplicate",5);noSteps()
        refresh("elsewhere",6);noSteps()
        refresh("revised",7)
        point("receive",0,"১. Read the revised instructions");point("receive",1,"২. Check the revised terms")
        mark("no-obsolete-rows");onNodeWithTag("sch-process-receive-2").assertDoesNotExist()
        onNodeWithText("৩. If accepted, await the sample notice").assertDoesNotExist()
        onAllNodes(hasSetTextAction()).assertCountEquals(0)
        mark("tap-give");mode.set("listed");onNodeWithText("Give").performClick();waitFor(8)
        point("give",2,"৩. The publisher checks the sample")
        mark("tap-back");onNodeWithContentDescription("Back").performClick()
        mark("wait-home");lastRootCount=-1
        waitUntil(8000) { onAllNodesWithTag("home-list").fetchSemanticsNodes(atLeastOneRootRequired=false)
            .size.also { lastRootCount=it }>0 }
        mark("check-totals");runOnIdle { assertEquals(8,reads.get());assertEquals(0,external.get()) }
        println("SCHOLARSHIP_DIAGNOSTIC success "+state())
    } catch (t:Throwable) {
        val observation="SCHOLARSHIP_DIAGNOSTIC failure "+state()+" type="+t.javaClass.simpleName
        println(observation);throw AssertionError(observation,t)
    }
}
