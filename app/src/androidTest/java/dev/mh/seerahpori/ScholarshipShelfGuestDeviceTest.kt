package dev.mh.seerahpori

import android.os.Bundle
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Two independent, anonymous MainActivity journeys. No scholarship detail, application or payment is opened. */
@RunWith(AndroidJUnit4::class)
class ScholarshipShelfGuestDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private data class Choice(val title:String,val path:String,val price:String)
    private data class Shelf(val lines:List<String>,val choices:List<Choice>)
    private val slugPattern="[a-z0-9]+(?:-[a-z0-9]+)*"
    private val legacy=Regex("/scholarship/give/course/"+slugPattern)
    private val campaign=Regex("/scholarship/course/"+slugPattern)
    private val application=Regex("/scholarship/apply/course/"+slugPattern)

    private fun source(url:String):Shelf {
        val doc=PublicDiscovery.fetch(url)
        assertEquals(url,doc.location())
        val lines=doc.select("main section#products > .sch-products__head > ol.sch-steps > li").map {
            it.select("span").single().text()+". "+it.ownText()
        }
        val choices=doc.select("main section#products > ul.sch-grid > li.sch-card").map {
            Choice(it.select(".gift-card__title").single().text(),it.select("a.sch-card__cta[href]").single().attr("href"),
                it.select(".sch-card__price").single().text())
        }
        assertTrue(lines.size>=2)
        assertTrue(choices.isNotEmpty())
        assertEquals(choices.size,choices.map { it.title }.distinct().size)
        assertEquals(choices.size,choices.map { it.path }.distinct().size)
        return Shelf(lines,choices)
    }
    private fun n(tag:String)=ui.onNodeWithTag(tag)
    private fun await(tag:String)=ui.waitUntil(45000) {
        ui.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()
    }
    private fun openScholarships() {
        await("home-list")
        n("home-list").performScrollToNode(hasText("Scholarships"))
        ui.onNodeWithText("Scholarships").performClick()
    }
    private fun backHome() {
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        await("home-list");n("public-discovery-list").assertDoesNotExist()
    }
    private fun note(s:String) {
        InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply { putString("stream",s+"\n") })
    }
    private fun visit(kind:String,shelf:Shelf) {
        await("public-discovery-list")
        val list=n("public-discovery-list")
        shelf.lines.forEachIndexed { i,line ->
            val tag="sch-process-"+kind+"-"+i
            list.performScrollToNode(hasTestTag(tag));n(tag).assertTextEquals(line)
        }
        n("sch-process-"+kind+"-"+shelf.lines.size).assertDoesNotExist()
        val other=if(kind=="give") "receive" else "give"
        n("sch-process-"+other+"-0").assertDoesNotExist()
        var enabled=0;var withheld=0
        for(item in shelf.choices) {
            val slug=item.path.substringAfterLast('/')
            val estimator="sch-estimate-open-"+slug
            val guide="sch-apply-open-"+slug
            list.performScrollToNode(hasText(item.title));ui.onNodeWithText(item.title).assertExists()
            // The card is one lazy item. Verify the published price too; absence is not tested
            // against a card that was never brought into composition.
            val price="Published price · "+item.price
            list.performScrollToNode(hasText(price));ui.onNodeWithText(item.title).assertExists()
            when {
                kind=="give" && legacy.matches(item.path) -> {
                    list.performScrollToNode(hasTestTag(estimator));n(estimator).assertIsEnabled();enabled++
                    n(guide).assertDoesNotExist()
                }
                kind=="give" && campaign.matches(item.path) -> {
                    n(estimator).assertDoesNotExist();n(guide).assertDoesNotExist();withheld++
                }
                kind=="receive" && application.matches(item.path) -> {
                    list.performScrollToNode(hasTestTag(guide));n(guide).assertIsEnabled();enabled++
                    n(estimator).assertDoesNotExist()
                }
                else -> fail("Unexpected public route family on "+kind+"; do not infer an action")
            }
        }
        ui.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        note("Scholarship "+kind+": "+shelf.lines.size+" ordered rows; "+shelf.choices.size+
            " named course cards; "+enabled+" appropriate actions enabled; "+withheld+" campaign estimators withheld.")
    }

    @Test fun guestGiveShowsThePublishedInstructionsWithoutInventingACampaignEstimator() {
        val give=source(Site.SCHOLARSHIP)
        openScholarships();visit("give",give)
        // Retain the original round trip and distinction in addition to the independent Receive test.
        ui.onNodeWithText("Receive").performClick()
        val receive=source(Site.SCHOLARSHIP_APPLY)
        assertNotEquals(give.lines,receive.lines);visit("receive",receive)
        ui.onNodeWithText("Give").performClick();visit("give",give)
        backHome();note("Scholarship Give -> Receive -> Give -> Home completed.")
    }

    @Test fun guestReceiveReadsTheCurrentStepsAndReturnsHomeWithoutRequiringAGiveAction() {
        val receive=source(Site.SCHOLARSHIP_APPLY)
        openScholarships()
        // Entry selects Give by default. Go directly to Receive without requiring Give data,
        // a Give button, a Give detail response, or a result from the other instrumentation.
        ui.onNodeWithText("Receive").performClick();visit("receive",receive)
        backHome();note("Independent Scholarship Receive -> Home completed; no action opened.")
    }
}
