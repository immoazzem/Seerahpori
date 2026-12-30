package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CampaignFaqWithdrawalDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun refreshRemovesWithdrawnFaqWithoutRemovingIndependentCountPlan() {
        val hidden=AtomicBoolean(false)
        val reads=AtomicInteger()
        val c=CampaignFaqFixture.choice()
        ui.setContent { StudyTheme(true) { CampaignCountPage(c,{}) {
            val m=CampaignFaqFixture.main()
            reads.incrementAndGet()
            if(hidden.get()) m.select(".faq").remove()
            CountPreview(c,listOf(1,5,10,25,50,100),CampaignQuestions.read(c,m))
        } } }
        fun n(tag:String)=ui.onNodeWithTag(tag)
        ui.waitUntil(18000) {ui.onAllNodesWithTag("campaign-preview").fetchSemanticsNodes().isNotEmpty()}
        n("campaign-preview").performScrollToNode(hasTestTag("campaign-faq-question-1"))
        n("campaign-faq-question-1").performClick()
        n("campaign-preview").performScrollToNode(hasTestTag("campaign-faq-answer-1"))
        n("campaign-faq-answer-1").assertTextEquals("Sample answer B")
        hidden.set(true)
        ui.onNodeWithContentDescription("Refresh").performClick()
        // Tree-first polling before using the new list; do not accept the old loaded generation.
        ui.waitUntil(18000) {
            ui.onAllNodesWithTag("campaign-preview").fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() &&
            reads.get()==2 && ui.onAllNodesWithTag("campaign-faq-answer-1").fetchSemanticsNodes(atLeastOneRootRequired=false).isEmpty()
        }
        n("campaign-preview").performScrollToNode(hasTestTag("campaign-donor"))
        n("campaign-donor").assertTextEquals("Your share: ৳17")
        n("campaign-preview").performScrollToNode(hasText("Preview of the published presets only, not an ordinary course fee or a guaranteed charge. No payment or place is reserved."))
        assertTrue("Withdrawn question cannot be reached anywhere in the refreshed list",runCatching { n("campaign-preview").performScrollToNode(hasTestTag("campaign-faq-question-0")) }.isFailure)
        n("campaign-faq-question-0").assertDoesNotExist();n("campaign-faq-question-1").assertDoesNotExist()
        n("campaign-faq-answer-1").assertDoesNotExist();ui.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }
}
