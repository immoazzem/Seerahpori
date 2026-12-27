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
class ScholarshipApplicationGuideScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val choice=ScholarshipGuideChoice(Site.ROOT+"/scholarship/apply/course/example","Example","Open")
    private fun data(c:ScholarshipGuideChoice)=ScholarshipGuide(c,listOf("Stage 1","Stage 2","Stage 3","Stage 4"),
        listOf("Your name","Mobile","Email","WhatsApp","District").map { GuideField(it,"") },"Same number",listOf("North","South"),"Published award")
    @Test fun refreshingAWithdrawnListingErasesBothPublicInformationAndLocalControls() {
        val withdrawn=AtomicBoolean(false)
        ui.setContent { StudyTheme(true) { ScholarshipApplicationGuidePage(choice,{}, { if(withdrawn.get()) error("withdrawn");data(it) }) } }
        ui.waitUntil(12000) { ui.onAllNodesWithTag("sch-apply-body").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithTag("sch-apply-body").performScrollToNode(hasTestTag("sch-apply-districts"))
        ui.onNodeWithTag("sch-apply-districts").performScrollTo().performClick()
        ui.onNodeWithTag("sch-apply-body").performScrollToNode(hasText("South"))
        withdrawn.set(true);ui.onNodeWithContentDescription("Refresh guide").performClick()
        ui.waitUntil(12000){ui.onAllNodesWithText("Couldn’t load this page").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithTag("sch-apply-body").assertDoesNotExist()
        ui.onNodeWithText("South").assertDoesNotExist()
        ui.onNodeWithTag("sch-apply-back").assertHasClickAction()
        ui.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }
    @Test fun mismatchedDetailCannotShowAnotherCoursesChecklistOrHint() {
        ui.setContent { StudyTheme(true) { ScholarshipApplicationGuidePage(choice,{}) { data(choice.copy(url=Site.ROOT+"/scholarship/apply/course/other")) } } }
        ui.waitUntil(12000){ui.onAllNodesWithText("Couldn’t load this page").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithTag("sch-apply-body").assertDoesNotExist()
        ui.onNodeWithTag("sch-apply-same-number").assertDoesNotExist()
    }
}
