package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScholarshipEstimateScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val chosen=ScholarshipOffer(Site.ROOT+"/scholarship/give/course/sample","Synthetic course",17)

    @Test fun refreshingWithdrawnOfferRemovesOldResultAndCannotPretendToPay() {
        val withdrawn=AtomicBoolean(false)
        ui.setContent { StudyTheme(true) {
            ScholarshipEstimatePage(chosen,{}) { if(withdrawn.get()) error("Withdrawn"); ScholarshipPlan(it,listOf(3,8),3) }
        } }
        ui.waitUntil(12000) { ui.onAllNodesWithTag("sch-estimate-body").fetchSemanticsNodes().isNotEmpty() }
        val list=ui.onNodeWithTag("sch-estimate-body")
        fun scroll(tag:String)=list.performScrollToNode(hasTestTag(tag))
        scroll("sch-estimate-total");ui.onNodeWithTag("sch-estimate-total").assertTextEquals("৳51")
        scroll("sch-estimate-mode-amount");ui.onNodeWithTag("sch-estimate-mode-amount").performClick()
        scroll("sch-estimate-input");ui.onNodeWithTag("sch-estimate-input").performTextReplacement("8517")
        scroll("sch-estimate-unused");ui.onNodeWithTag("sch-estimate-unused").assertTextEquals("৳17")
        ui.onNodeWithTag("sch-estimate-people").assertTextEquals("500")
        scroll("sch-estimate-input");ui.onNodeWithTag("sch-estimate-input").performTextReplacement("2.5")
        ui.onNodeWithTag("sch-estimate-total").assertDoesNotExist()
        withdrawn.set(true)
        ui.onNodeWithContentDescription("Refresh estimate").performClick()
        ui.waitUntil(12000){ui.onAllNodesWithText("Couldn’t load this page").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithTag("sch-estimate-body").assertDoesNotExist()
        ui.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        ui.onNodeWithTag("sch-estimate-back").assertHasClickAction()
    }
    @Test fun responseForAnotherOfferNeverDisplaysItsEstimate() {
        ui.setContent { StudyTheme(true) { ScholarshipEstimatePage(chosen,{}) {
            ScholarshipPlan(chosen.copy(url=Site.ROOT+"/scholarship/give/course/other"),listOf(1),1)
        } } }
        ui.waitUntil(12000){ui.onAllNodesWithText("Couldn’t load this page").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithTag("sch-estimate-body").assertDoesNotExist()
    }
}
