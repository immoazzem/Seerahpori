package dev.mh.seerahpori

import android.os.Bundle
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
class CampaignFaqDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun n(s:String)=ui.onNodeWithTag(s)
    private fun await(s:String)=ui.waitUntil(45000){ui.onAllNodesWithTag(s).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()}
    private fun back()=ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
    private fun check(slug:String) {
        val path="/scholarship/course/"+slug
        val r=Jsoup.connect(Site.ROOT+path).header("Cache-Control","no-cache").followRedirects(false).timeout(15000).execute()
        assertEquals(200,r.statusCode());assertEquals(Site.ROOT+path,r.url().toString())
        val d=r.parse();assertEquals(path,d.select("link[rel=canonical]").single().attr("href"))
        val group=if(slug=="seerah-shikkha") ".ssp-faq > .faq" else ".qsp-faq > .home-faq__list"
        val rows=d.select(group+" > details")
        assertEquals(6,rows.size);assertTrue(rows[0].hasAttr("open"));assertTrue(rows.drop(1).none {it.hasAttr("open")})
        val questions=rows.map {it.select("summary").single().ownText()}
        val answers=rows.map {it.select("p").single().text()}
        await("home-list")
        n("home-list").performScrollToNode(hasText("Scholarships"));ui.onNodeWithText("Scholarships").performClick()
        await("public-discovery-list")
        val button="campaign-open-"+slug
        n("public-discovery-list").performScrollToNode(hasTestTag(button))
        val before=n(button).fetchSemanticsNode().boundsInRoot.top
        n(button).performClick();await("campaign-preview")
        val list=n("campaign-preview")
        fun scroll(tag:String){list.performScrollToNode(hasTestTag(tag))}
        fun q(i:Int)="campaign-faq-question-"+i
        fun a(i:Int)="campaign-faq-answer-"+i
        scroll(a(0));n(a(0)).assertTextEquals(answers[0])
        scroll(q(0));n(q(0)).assertTextEquals(questions[0]+"  −").performClick();n(a(0)).assertDoesNotExist()
        for(i in 1..5) {
            scroll(q(i));n(q(i)).assertTextEquals(questions[i]+"  +").performClick()
            scroll(a(i));n(a(i)).assertTextEquals(answers[i])
            if(i>1) {scroll(q(i-1));n(q(i-1)).assertTextEquals(questions[i-1]+"  +");n(a(i-1)).assertDoesNotExist()}
        }
        ui.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        back();await("public-discovery-list");n(button).assertIsDisplayed()
        val after=n(button).fetchSemanticsNode().boundsInRoot.top
        assertEquals("Give shelf position after Back",before,after,2f)
        back();await("home-list")
        InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply {
            putString("stream","CAMPAIGN_FAQ "+slug+": 6 independently matched questions and answers; exclusive expansion; shelf top "+before+" -> "+after+"; Home restored.\n")
        })
    }
    @Test fun seerahFaqFromGuestHome()=check("seerah-shikkha")
    @Test fun quranFaqFromGuestHome()=check("quran-shikhi")
}
