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

@RunWith(AndroidJUnit4::class)
class ScholarshipShelfGuestDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun guestReadsTheCurrentSponsorAndApplicantInstructionsBeforeChoosingACourse() {
        data class Shelf(val lines:List<String>,val choices:List<Pair<String,String>>)
        fun source(url:String):Shelf {
            val doc=PublicDiscovery.fetch(url)
            assertEquals(url,doc.location())
            val lines=doc.select("main section#products > .sch-products__head > ol.sch-steps > li").map {
                it.select("span").single().text()+". "+it.ownText()
            }
            val choices=doc.select("main section#products > ul.sch-grid > li.sch-card").map {
                it.select(".gift-card__title").single().text() to it.select("a.sch-card__cta[href]").single().attr("href").substringAfterLast('/')
            }
            assertTrue(lines.size>=2);assertTrue(choices.isNotEmpty());assertEquals(choices.size,choices.distinct().size)
            return Shelf(lines,choices)
        }
        val give=source(Site.SCHOLARSHIP);val receive=source(Site.SCHOLARSHIP_APPLY)
        assertNotEquals("The independent tabs must be observably different",give.lines,receive.lines)
        fun n(tag:String)=ui.onNodeWithTag(tag)
        fun await(tag:String)=ui.waitUntil(45000) {
            ui.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()
        }
        fun visit(kind:String,source:Shelf) {
            await("public-discovery-list")
            val list=n("public-discovery-list")
            source.lines.forEachIndexed { i,line ->
                val tag="sch-process-"+kind+"-"+i
                list.performScrollToNode(hasTestTag(tag));n(tag).assertTextEquals(line)
            }
            n("sch-process-"+kind+"-"+source.lines.size).assertDoesNotExist()
            val other=if(kind=="give") "receive" else "give"
            n("sch-process-"+other+"-0").assertDoesNotExist()
            for((title,slug) in source.choices) {
                list.performScrollToNode(hasText(title));ui.onNodeWithText(title).assertExists()
                val action=(if(kind=="give") "sch-estimate-open-" else "sch-apply-open-")+slug
                list.performScrollToNode(hasTestTag(action));n(action).assertIsEnabled()
            }
            ui.onAllNodes(hasSetTextAction()).assertCountEquals(0)
            InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply {
                putString("stream","Scholarship shelf "+kind+": "+source.lines.size+" independently matched ordered steps; "+source.choices.size+" existing course actions enabled, none opened.\n")
            })
        }
        n("home-list").performScrollToNode(hasText("Scholarships"));ui.onNodeWithText("Scholarships").performClick()
        visit("give",give)
        ui.onNodeWithText("Receive").performClick();visit("receive",receive)
        // Switching tabs re-fetches; the sponsor's steps must still match, not reuse the applicant's last row.
        ui.onNodeWithText("Give").performClick();visit("give",give)
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        await("home-list");n("public-discovery-list").assertDoesNotExist()
    }
}
