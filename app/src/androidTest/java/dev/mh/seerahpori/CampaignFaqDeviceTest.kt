package dev.mh.seerahpori

import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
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
    private fun note(message:String) {
        InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply {putString("stream",message+"\n")})
    }
    // Independent Android accessibility read, not Compose's selector or the app's language preference.
    private fun visibleExact(label:String):List<AccessibilityNodeInfo> {
        val root=InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow ?: return emptyList()
        if(root.packageName?.toString()!="dev.mh.seerahpori") return emptyList()
        return root.findAccessibilityNodeInfosByText(label).filter { it.isVisibleToUser && it.text?.toString()==label }
    }
    private fun freshHome() {
        await("home-list")
        ui.onNodeWithText("সীরাহ পড়ি").assertIsDisplayed()
        ui.onNodeWithText("EN").assertIsDisplayed()
        var end=SystemClock.elapsedRealtime()+10000
        while(SystemClock.elapsedRealtime()<end && (visibleExact("সীরাহ পড়ি").isEmpty() || visibleExact("EN").isEmpty())) SystemClock.sleep(100)
        assertTrue("Independent native package/title proof",visibleExact("সীরাহ পড়ি").isNotEmpty())
        assertTrue("Independent native language toggle proof",visibleExact("EN").isNotEmpty())
        val packageName=InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow?.packageName?.toString()
        assertEquals("dev.mh.seerahpori",packageName)
        ui.activityRule.scenario.onActivity { assertFalse("Unseeded fresh install",StudyStore(it).english) }
        val initial=visibleExact("বৃত্তি").size
        note("FAQ_HOME package="+packageName+"; locale=bn; visible title and EN switch; initial visible Bengali scholarship nodes="+initial)
        n("home-list").performScrollToNode(hasText("বৃত্তি"))
        ui.onNodeWithText("বৃত্তি").assertIsDisplayed().assertHasClickAction()
        end=SystemClock.elapsedRealtime()+10000
        while(SystemClock.elapsedRealtime()<end && visibleExact("বৃত্তি").isEmpty()) SystemClock.sleep(100)
        assertTrue("Independent visible Bengali scholarship control",visibleExact("বৃত্তি").isNotEmpty())
        note("FAQ_HOME exact Bengali scholarship control visible before click, confirmed independently")
        ui.onNodeWithText("বৃত্তি").performClick()
    }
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
        freshHome()
        await("public-discovery-list")
        val button="campaign-open-"+slug
        n("public-discovery-list").performScrollToNode(hasTestTag(button))
        val before=n(button).fetchSemanticsNode().boundsInRoot.top
        n(button).performClick();await("campaign-preview")
        val list=n("campaign-preview")
        fun scroll(tag:String){list.performScrollToNode(hasTestTag(tag))}
        fun q(i:Int)="campaign-faq-question-"+i
        fun a(i:Int)="campaign-faq-answer-"+i
        scroll(a(0));n(a(0)).assertTextEquals(answers[0]);note("CAMPAIGN_FAQ_ROW "+slug+" 0 source answer matched")
        scroll(q(0));n(q(0)).assertTextEquals(questions[0]+"  −").performClick();n(a(0)).assertDoesNotExist()
        for(i in 1..5) {
            scroll(q(i));n(q(i)).assertTextEquals(questions[i]+"  +").performClick()
            scroll(a(i));n(a(i)).assertTextEquals(answers[i]);note("CAMPAIGN_FAQ_ROW "+slug+" "+i+" source answer matched")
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
