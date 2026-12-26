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
class CampaignInstructorDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun guestReadsOnlyTheExplicitlyExpandedInstructorAndBackRestoresCourseSearch() {
        // Independent publisher oracle. The same public button was operated both ways in Chromium.
        val doc=Jsoup.connect(PublicCampaign.URL).followRedirects(false).timeout(18000).get()
        val body=doc.select("section[aria-labelledby=lp-instructor] li.lp-teacher > div.lp-teacher__body").single()
        val name=body.selectFirst("h3")!!.text()
        val summary=body.children().single { it.tagName()=="p" && it.hasClass("lp-teacher__bio") }.text()
        val siteButton=body.select("button[type=button][aria-controls]").single()
        assertEquals("false",siteButton.attr("aria-expanded"));val more=siteButton.ownText()
        assertEquals("আরও পড়ুন",more)
        val target=doc.getElementById(siteButton.attr("aria-controls"))!!
        assertTrue(target.parent()===body && target.hasAttr("hidden"))
        val parts=target.children().single().wholeText().trim().split(Regex("\\n\\s*\\n"))
        assertEquals(3,parts.size);assertTrue(parts.all { it.length>40 })
        val faq=doc.select("section[aria-labelledby=lp-faq] details").first()!!
        val question=faq.select("summary > span:not([aria-hidden])").single().text()
        val answer=faq.select("p.faq__answer").single().text()
        fun await(tag:String)=ui.waitUntil(35000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()}
        fun jump(list:String,matcher:SemanticsMatcher)=ui.onNodeWithTag(list).performScrollToNode(matcher)
        fun gotoText(list:String,text:String) {jump(list,hasText(text));ui.onNodeWithText(text).assertExists()}
        fun back()=ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        val query="কমপ্লিট লার্নিং বান্ডেল"
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"));ui.onNodeWithText("All courses").performClick()
        await("public-course-search");ui.onNodeWithTag("public-course-search").performTextInput(query)
        jump("public-course-list",hasText("View details"));ui.onNodeWithText("View details").performClick()
        await("public-course-detail");jump("public-course-detail",hasTestTag("view-campaign"));ui.onNodeWithTag("view-campaign").performClick();await("campaign-list")
        fun enter(){jump("campaign-list",hasTestTag("campaign-guide-open"));ui.onNodeWithTag("campaign-guide-open").performClick();await("campaign-guide-list")}
        val list="campaign-guide-list";val control="guide-instructor:"+name
        fun button(label:String,state:String):SemanticsNodeInteraction {
            jump(list,hasTestTag(control));return ui.onNodeWithTag(control).assertHasClickAction().assertTextContains(label)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,state))
        }
        enter();gotoText(list,name);gotoText(list,summary)
        button(more,"Collapsed");parts.forEach {ui.onNodeWithText(it).assertDoesNotExist()}
        jump(list,hasTestTag("guide-q:"+question));ui.onNodeWithTag("guide-q:"+question).performClick();gotoText(list,answer)
        button(more,"Collapsed").performSemanticsAction(SemanticsActions.Expand)
        // First paragraph is inserted immediately below the excerpt, before the same close button.
        ui.waitUntil(35000){ui.onAllNodesWithText(parts.first()).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() ||
            ui.onAllNodesWithText("কম দেখুন").fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()}
        parts.forEach {gotoText(list,it)}
        button("কম দেখুন","Expanded").performSemanticsAction(SemanticsActions.Collapse)
        button(more,"Collapsed");parts.forEach {ui.onNodeWithText(it).assertDoesNotExist()}
        gotoText(list,answer)
        button(more,"Collapsed").performClick()
        ui.waitUntil(35000){ui.onAllNodesWithText(parts.first()).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() ||
            ui.onAllNodesWithText("কম দেখুন").fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()}
        gotoText(list,parts.last());back();await("campaign-list")
        enter();button(more,"Collapsed");ui.onNodeWithContentDescription("Back to campaign").performClick();await("campaign-list")
        back();await("public-course-detail");back();await("public-course-search");ui.onNodeWithTag("public-course-search").assertTextContains(query)
        InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply {putString("stream",
            "Instructor: public 3-paragraph profile matched after tap, accessible expand/collapse, retained open FAQ, fresh guide initially closed, both return controls and original bundle search. Paragraph lengths="+parts.map { it.length }+"\n")})
    }
}
