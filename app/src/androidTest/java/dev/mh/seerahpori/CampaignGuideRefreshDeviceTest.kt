package dev.mh.seerahpori

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class CampaignGuideRefreshDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun refreshReplacesTheOpenedAnswerAndRemovesAWithdrawnSectionAndEntry() {
        fun info(answer:String?,outcomes:Boolean) : CampaignInfo {
            fun section(id:String,body:String)="<section class=lp-section aria-labelledby='$id'><div class='container lp-narrow'><h2 class=lp-title id='$id'>$id</h2>$body</div></section>"
            val faq=answer?.let { section("lp-faq","<div class=faq><details class=faq__item><summary class=faq__question><span>Question?</span></summary><p class=faq__answer>$it</p></details></div>") }.orEmpty()
            val learn=if(outcomes)section("lp-learn","<ul class=lp-checks><li>Old outcome</li></ul>") else ""
            return PublicCampaign.parse(Jsoup.parse("<link rel=canonical href='/lp/quran-shikhi'><main><section class=lp-hero><h1 class=lp-hero__title>Campaign</h1><p class=lp-hero__highlight>Intro</p></section>$faq$learn</main>"),Instant.now())
        }
        val prev=info("First published answer",true);val edit=info("Changed public answer",false);val gone=info(null,false)
        val n=AtomicInteger();val calls=mutableListOf<String>()
        ui.setContent { StudyTheme(true) { PublicCampaignPage({},{calls.add(it)}) {
            when(n.getAndIncrement()) {0,1->prev;2->edit;else->gone}
        } } }
        fun await(tag:String)=ui.waitUntil(12000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()}
        fun scroll(tag:String,to:SemanticsMatcher)=ui.onNodeWithTag(tag).performScrollToNode(to)
        await("campaign-list");scroll("campaign-list",hasTestTag("campaign-guide-open"));ui.onNodeWithTag("campaign-guide-open").performClick()
        await("campaign-guide-list");scroll("campaign-guide-list",hasText("Old outcome"));ui.onNodeWithText("Old outcome").assertIsDisplayed()
        val row="guide-q:Question?"
        scroll("campaign-guide-list",hasTestTag(row));ui.onNodeWithTag(row).performClick()
        ui.onNodeWithText("First published answer").assertIsDisplayed()
        ui.onNodeWithContentDescription("Refresh").performClick();ui.waitUntil(12000){n.get()==3}
        await(row);ui.onNodeWithText("Old outcome").assertDoesNotExist();ui.onNodeWithText("First published answer").assertDoesNotExist()
        ui.onNodeWithText("Changed public answer").assertDoesNotExist();ui.onNodeWithTag(row).performClick()
        ui.onNodeWithText("Changed public answer").assertIsDisplayed()
        ui.onNodeWithContentDescription("Refresh").performClick();await("campaign-guide-unavailable")
        ui.onNodeWithTag(row).assertDoesNotExist();ui.onNodeWithText("Changed public answer").assertDoesNotExist()
        ui.onNodeWithContentDescription("Back to campaign").performClick();await("campaign-list")
        ui.onNodeWithTag("campaign-guide-open").assertDoesNotExist()
        ui.runOnIdle {assertEquals(5,n.get());assertTrue(calls.isEmpty())}
        InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply { putString("stream",
            "Guide refresh: changed answer used only after a new tap; old answer, outcome and then withdrawn guide removed over five anonymous controlled responses, with no outbound action.\n") })
    }
}
