package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*

/** Real guest Home and scholarship screens. Only the anonymous shelf responses are controlled. */
internal fun ComposeContentTestRule.checkScholarshipStepReplacement(historicalFirstGate:Boolean=false) {
    val mode=AtomicReference("listed")
    val starts=AtomicInteger()
    val reads=AtomicInteger()
    val lastLoad=AtomicReference("none")
    val external=AtomicInteger()
    val trail=CopyOnWriteArrayList<String>()
    val profile=if(historicalFirstGate) "historical_first_gate" else "tree_first_witness"
    var phase="setup"
    var lastRootCount=-1 // -1 means no semantics query completed.
    var treeQueries=0
    var historicalOutcome="not_run"
    fun mark(label:String) { phase=label }
    fun state()="profile="+profile+" phase="+phase+" starts="+starts.get()+" reads="+reads.get()+" lastLoad="+lastLoad.get()+
        " treeQueries="+treeQueries+" rootCount="+lastRootCount+" mode="+mode.get()+" external="+external.get()+
        " trace="+trail.joinToString(",")
    fun report(event:String) { println("SCHOLARSHIP_DIAGNOSTIC "+event+" "+state()) }
    fun query(tag:String):Int {
        treeQueries++
        return onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).size.also { lastRootCount=it }
    }
    try {
        mark("mount")
        setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.incrementAndGet()},{},{_,_->},{},
                loadDiscovery={ route ->
                    require(route==Site.SCHOLARSHIP || route==Site.SCHOLARSHIP_APPLY)
                    val name=if(route==Site.SCHOLARSHIP) "give" else "receive"
                    val observed=mode.get()
                    val n=starts.incrementAndGet()
                    lastLoad.set(name+"-"+observed+"-started")
                    trail.add("enter"+n+":"+name+":"+observed)
                    try {
                        PublicDiscovery.parse(route,ScholarshipShelfFixture.page(route,observed)).also {
                            trail.add("exit"+n+":"+name+":"+observed)
                            lastLoad.set(name+"-"+observed+"-parsed");reads.incrementAndGet()
                        }
                    } catch(t:Throwable) {
                        lastLoad.set(name+"-"+observed+"-"+t.javaClass.simpleName)
                        trail.add("error"+n+":"+t.javaClass.simpleName);throw t
                    }
                })
        } }
        fun list()=onNodeWithTag("public-discovery-list")
        fun catalogGate(n:Int,treeFirst:Boolean,label:String) {
            mark(label+"-"+n);lastRootCount=-1;treeQueries=0
            val started=System.nanoTime()
            // Both predicates require the original exactly-one list and exactly n completed reads.
            // The only difference is which operand is evaluated first on every poll.
            try {
                if(treeFirst) waitUntil(20000) { query("public-discovery-list")==1 && reads.get()==n }
                else waitUntil(20000) { reads.get()==n && query("public-discovery-list")==1 }
            } catch(t:ComposeTimeoutException) {
                // No further semantics inspection before reporting the original expiry.
                report("timeout elapsedMs="+((System.nanoTime()-started)/1_000_000L));throw t
            }
            assertEquals("Unplanned callback entry at "+phase,n,starts.get())
            assertEquals("Unplanned callback completion at "+phase,n,reads.get())
            report("exact elapsedMs="+((System.nanoTime()-started)/1_000_000L))
        }
        fun waitFor(n:Int) {
            if(n!=1 || !historicalFirstGate) {
                catalogGate(n,true,"tree-gate");return
            }
            // Same tap in a separate, new test activity. Do not read the tree first.
            try {
                catalogGate(1,false,"historical-gate")
                historicalOutcome="exact_no_timeout"
                report("historical_outcome="+historicalOutcome)
            } catch(t:ComposeTimeoutException) {
                // Accept only the precise prior symptom in the diagnostic control.
                // Other kinds of timeout are test failures, not environmental excuses.
                assertEquals("Historical timeout after an unexpected callback",0,starts.get())
                assertEquals("Historical timeout after an unexpected completed read",0,reads.get())
                assertEquals("UI was already queried during the historical timeout",0,treeQueries)
                assertEquals(-1,lastRootCount)
                assertEquals("none",lastLoad.get())
                assertTrue(trail.isEmpty())
                assertEquals(0,external.get())
                historicalOutcome="timeout_before_loader_and_tree"
                report("historical_outcome="+historicalOutcome)
                // Additional observation of an already failed historical gate, not a pass
                // within its original deadline. No second tap or direct loader invocation.
                // A separate fresh activity must pass the real witness without recovery.
                catalogGate(1,true,"after-historical-timeout-diagnostic")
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
        mark("wait-home");lastRootCount=-1;treeQueries=0
        val returning=System.nanoTime()
        waitUntil(8000) { query("home-list")>0 }
        report("home_exact elapsedMs="+((System.nanoTime()-returning)/1_000_000L))
        mark("check-totals");runOnIdle {
            assertEquals(8,reads.get());assertEquals(8,starts.get());assertEquals(0,external.get())
            val expected=listOf("give:listed","receive:listed","receive:withdrawn","receive:mixed",
                "receive:duplicate","receive:elsewhere","receive:revised","give:listed")
            assertEquals(expected.flatMapIndexed { i,step -> listOf("enter"+(i+1)+":"+step,"exit"+(i+1)+":"+step) },trail.toList())
        }
        report("success historical_outcome="+historicalOutcome)
    } catch (t:Throwable) {
        val observation="SCHOLARSHIP_DIAGNOSTIC failure "+state()+" type="+t.javaClass.simpleName
        println(observation);throw AssertionError(observation,t)
    }
}
