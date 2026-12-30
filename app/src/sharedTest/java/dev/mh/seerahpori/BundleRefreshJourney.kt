package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*

/** Exercise the real catalog -> selected detail -> toolbar Refresh. Only the source HTML and
 * catalog are synthetic. Probes distinguish entering the loader, parsing, and returning a result.
 * Reading the semantics tree can synchronize the host, so never read it before the raw snapshot. */
internal class BundleRefreshJourney(private val ui:ComposeContentTestRule,private val report:(String)->Unit) {
    private val f=BundleComparisonFixture
    private val detail="public-course-detail"
    private val panel="bundle-price-comparison"
    private val withdrawn=f.html(sum="")
    private val source=AtomicReference(f.html())
    private val entered=AtomicInteger()
    private val completed=AtomicInteger()
    private val failed=AtomicInteger()
    private val catalog=AtomicInteger()
    private val external=AtomicInteger()
    private val events=CopyOnWriteArrayList<String>()

    private fun node(tag:String)=ui.onNodeWithTag(tag)
    private fun count(matcher:SemanticsMatcher)=ui.onAllNodes(matcher).fetchSemanticsNodes(atLeastOneRootRequired=false).size
    private fun await(tag:String)=ui.waitUntil(15000){count(hasTestTag(tag))>0}
    private data class Flight(val catalogs:Int,val enters:Int,val exits:Int,val errors:Int,val external:Int,val trail:String) {
        override fun toString():String {
            val state=when {
                errors>0 -> "callback_error"
                enters>2 || exits>2 -> "extra_read"
                enters>exits -> "inside_callback"
                exits==1 -> "second_callback_not_entered"
                exits==2 -> "exactly_two_completed"
                else -> "no_completed_read"
            }
            return "catalog="+catalogs+" entered="+enters+" completed="+exits+
                " failed="+errors+" external="+external+" state="+state+" trace="+trail
        }
    }
    private fun counts()=synchronized(events) {
        Flight(catalog.get(),entered.get(),completed.get(),failed.get(),external.get(),events.joinToString(","))
    }
    private fun surface()="detail="+count(hasTestTag(detail))+" catalogList="+count(hasTestTag("public-course-list"))+
        " loadError="+count(hasText("Couldn’t load this page"))+" panelComposed="+count(hasTestTag(panel))
    private fun inspectAfterFailure(mode:String,t:Throwable):Nothing {
        // Snapshot first. The later tree inspection may deliver a queued Compose frame.
        val before=counts()
        report("mode="+mode+" failure="+t.javaClass.simpleName+" before_tree "+before)
        val after=runCatching { surface() }.getOrElse { "tree_error="+it.javaClass.simpleName }
        throw AssertionError("Refresh diagnostic "+mode+" "+before+"; after_tree "+after+" "+counts(),t)
    }

    private fun open(listed:PublicCourse=f.listing) {
        ui.setContent { StudyTheme(true) {
            PublicCourseCatalog({}, {external.incrementAndGet()},load={url ->
                check(url==Site.CATALOG);catalog.incrementAndGet()
                PublicCourseIndex(listOf(listed),emptyList())
            },loadDetail={url ->
                val markup=source.get()
                val n=synchronized(events) {
                    val seq=entered.incrementAndGet()
                    events.add("enter"+seq+":"+(if(url==f.url) "selected" else "wrong_url")+
                        ":"+(if(markup==withdrawn) "withdrawn" else "initial"))
                    seq
                }
                try {
                    check(url==f.url)
                    val parsed=PublicCourseDetails.parse(url,f.doc(markup))
                    synchronized(events) {
                        events.add("exit"+n+":"+(if(parsed.bundleComparison!=null) "panel" else "no_panel")+
                            ":"+(if(parsed.price==f.listing.price) "fee" else "wrong_fee"))
                        completed.incrementAndGet()
                    }
                    parsed
                } catch(t:Throwable) {
                    synchronized(events) { events.add("error"+n+":"+t.javaClass.simpleName);failed.incrementAndGet() }
                    throw t
                }
            })
        } }
        await("public-course-search");node("public-course-list").performScrollToNode(hasText("View details"))
        ui.onNodeWithText("View details").performClick();await(detail)
        node(detail).performScrollToNode(hasText("Published price"))
    }
    private fun panelMissing():Boolean {
        // Full lazy-column traversal: absence in a single viewport is insufficient.
        return try { node(detail).performScrollToNode(hasTestTag(panel));false } catch(e:AssertionError) {
            if(e.message.orEmpty().contains("No node found that matches") &&
                e.message.orEmpty().contains("in scrollable container")) true else throw e
        }
    }

    fun verifyWithdrawal(counterOnlyControl:Boolean) {
        val mode=if(counterOnlyControl) "counter_only_control" else "tree_and_counter"
        open()
        assertFalse("PUB07_SCOPED_COMPARISON_MISSING",panelMissing())
        val inside=hasAnyAncestor(hasTestTag(panel))
        for(s in listOf("Bundle price comparison","Bought separately · ৳১,২০০","Bundle price · ৳৩০০","You save · ৳৯০০ (৭৫% less)")) {
            ui.onNode(hasText(s) and inside).assertExists().assertHasNoClickAction()
        }
        ui.onAllNodes(hasClickAction() and inside).assertCountEquals(0)
        assertEquals(1,completed.get());assertEquals(1,entered.get());assertEquals(1,catalog.get())
        val refresh=ui.onNodeWithContentDescription("Refresh")
        refresh.assertIsDisplayed().assertHasClickAction()
        source.set(withdrawn)
        report("mode="+mode+" before_tap panel_rows=4 panel_click_targets=0 "+counts())
        // performClick exactly once. No test calls the loader directly or fabricates its result.
        refresh.performClick()
        if(counterOnlyControl) {
            // Historical probe, verbatim predicate and deadline. Do not query the semantics tree
            // or call waitForIdle here; capture all callback counts before any such observation.
            val outcome=try {
                ui.waitUntil(15000){completed.get()==2}
                "exactly_two"
            } catch(_:ComposeTimeoutException) {
                "timeout"
            }
            val countBeforeTree=counts()
            report("mode="+mode+" original_15s="+outcome+" before_tree "+countBeforeTree)
            if(outcome=="timeout" && (countBeforeTree.enters!=1 || countBeforeTree.exits!=1 || countBeforeTree.errors!=0)) {
                inspectAfterFailure(mode,AssertionError("Unexplained historical timeout: "+countBeforeTree))
            }
            // The next step is diagnostic for this control and is NOT a passing original gate.
            // A separate fresh activity must independently pass the normal gate within 15 s.
        }
        val start=System.nanoTime()
        try {
            // The same 15 seconds and exactly two completed reads, AND the real detail is active.
            // fetchSemanticsNodes synchronizes Robolectric's UI; source and callback are unchanged.
            ui.waitUntil(15000){count(hasTestTag(detail))==1 && completed.get()==2}
        } catch(t:Throwable) { inspectAfterFailure(mode,t) }
        report("mode="+mode+" synchronized_exact_gate_ms="+((System.nanoTime()-start)/1000000)+" "+counts())
        assertTrue("Withdrawing only the labeled panel must clear the comparison",panelMissing())
        node(detail).performScrollToNode(hasText("Published price"));ui.onNodeWithText("৳৩০০").assertExists()
        assertEquals(listOf("enter1:selected:initial","exit1:panel:fee","enter2:selected:withdrawn","exit2:no_panel:fee"),events.toList())
        assertEquals(1,catalog.get());assertEquals(2,entered.get());assertEquals(2,completed.get())
        assertEquals(0,failed.get());assertEquals(0,external.get())
        report("mode="+mode+" after_tap full_column_comparison_absent=true published_fee_retained=300 external=0 "+surface())
    }

    fun verifyDisagreeingCard() {
        open(f.listing.copy(title="Stale catalog name"))
        assertTrue(panelMissing());node(detail).performScrollToNode(hasText("Published price"))
        ui.onNodeWithText("৳৩০০").assertExists();assertEquals(0,external.get())
    }
}
