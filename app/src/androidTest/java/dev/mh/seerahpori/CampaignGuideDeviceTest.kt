package dev.mh.seerahpori

import android.os.Bundle
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CampaignGuideDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    @Test fun guestReadsCampaignGuideOpensIndependentDisclosuresAndReturnsToSearch() {
        val page=Jsoup.connect(PublicCampaign.URL).followRedirects(false).timeout(18000).get()
        fun rows(css:String)=page.select(css).eachText().also { assertTrue("Missing public section: "+css,it.isNotEmpty()) }
        val outcomes=rows("section[aria-labelledby=lp-learn] .lp-checks > li")
        val audience=rows("section[aria-labelledby=lp-audience] .lp-checks > li")
        val intro=rows("section[aria-labelledby=lp-intro] .lp-intro > .lp-intro__lead, .lp-intro__points > li > p")
        val features=rows("section[aria-labelledby=lp-intro] .lp-feature > .lp-feature__title, section[aria-labelledby=lp-intro] .lp-feature > .lp-feature__text")
        val faculty=rows("section[aria-labelledby=lp-instructor] .lp-teacher__body > h3, section[aria-labelledby=lp-instructor] .lp-teacher__body > p")
        val entries=page.select("section[aria-labelledby=lp-faq] div.faq > details")
        val faq=entries.map { it.select("summary > span:not([aria-hidden])").single().text() to it.select("p.faq__answer").single().text() }
        assertEquals(5,outcomes.size);assertEquals(6,audience.size);assertEquals(11,faq.size)
        assertEquals(0,entries.count { it.hasAttr("open") })
        fun await(tag:String)=ui.waitUntil(35000) { ui.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
        fun jump(list:String,matcher:SemanticsMatcher)=ui.onNodeWithTag(list).performScrollToNode(matcher)
        fun back()=ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        fun checkGuideText(value:String) { jump("campaign-guide-list",hasText(value));ui.onNodeWithText(value).assertExists() }
        fun question(value:String,state:String):SemanticsNodeInteraction {
            val tag="guide-q:"+value
            jump("campaign-guide-list",hasTestTag(tag))
            return ui.onNodeWithTag(tag).assertHasClickAction().assert(
                SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,state))
        }
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"));ui.onNodeWithText("All courses").performClick()
        await("public-course-search");val query="কমপ্লিট লার্নিং বান্ডেল"
        ui.onNodeWithTag("public-course-search").performTextInput(query)
        jump("public-course-list",hasText("View details"));ui.onNodeWithText("View details").performClick()
        await("public-course-detail");jump("public-course-detail",hasTestTag("view-campaign"))
        ui.onNodeWithTag("view-campaign").performClick();await("campaign-list")
        fun enter() { jump("campaign-list",hasTestTag("campaign-guide-open"));ui.onNodeWithTag("campaign-guide-open").performClick();await("campaign-guide-list") }
        enter()
        (intro+features+outcomes+faculty+audience).forEach(::checkGuideText)
        val (firstQ,firstA)=faq.first()
        for((q,a) in faq) {
            if(q==firstQ) question(q,"Collapsed").performSemanticsAction(SemanticsActions.Expand)
            else question(q,"Collapsed").performClick()
            question(q,"Expanded");checkGuideText(a)
            if(q!=firstQ) { question(q,"Expanded").performClick();question(q,"Collapsed");ui.onNodeWithText(a).assertDoesNotExist() }
        }
        question(firstQ,"Expanded");checkGuideText(firstA)
        question(firstQ,"Expanded").performSemanticsAction(SemanticsActions.Collapse);question(firstQ,"Collapsed");ui.onNodeWithText(firstA).assertDoesNotExist()
        back();await("campaign-list");ui.onNodeWithTag("campaign-guide-open").assertIsDisplayed()
        enter();ui.onNodeWithContentDescription("Back to campaign").performClick();await("campaign-list")
        back();await("public-course-detail");back();await("public-course-search");ui.onNodeWithTag("public-course-search").assertTextContains(query)
        InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply { putString("stream",
            "Guide: verified "+intro.size+" overview fields, "+features.size+" feature fields, "+outcomes.size+" outcomes, "+faculty.size+" visible instructor fields, "+audience.size+" audience rows, "+faq.size+" independent FAQ controls and answers. System/visible Back kept the campaign, bundle and search.\n") })
    }
}
