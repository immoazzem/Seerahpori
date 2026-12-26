package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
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
class PublicGiftPreviewScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val choice=PublicGiftChoice("sample","Sample","৳৫০","৳৭০")
    private fun template(c:PublicGiftChoice)=GiftCardTemplate(c,"কোর্স","Hello","A gift for you","Write a note",300)
    private fun waitTag(tag:String) { ui.waitUntil(12000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()} }
    private fun item(tag:String):SemanticsNodeInteraction {
        ui.onNodeWithTag("gift-preview-body").performScrollToNode(hasTestTag(tag));return ui.onNodeWithTag(tag)
    }
    @Test fun refreshingOrRestoringDoesNotRetainTheGreetingAndWithdrawnCardIsRemoved() {
        val gone=AtomicBoolean(false)
        val restore=StateRestorationTester(ui)
        restore.setContent { StudyTheme(true) { PublicGiftPreviewPage(choice,{}) {
            if(gone.get()) error("withdrawn") else template(it)
        } } }
        waitTag("gift-preview-body");item("gift-preview-editor").performTextReplacement("Local sample")
        item("gift-preview-message").assertTextEquals("Local sample")
        restore.emulateSavedInstanceStateRestore();waitTag("gift-preview-body")
        item("gift-preview-message").assertTextEquals("Write a note");item("gift-preview-count").assertTextEquals("0/300")
        item("gift-preview-editor").performTextReplacement("Another sample")
        ui.onNodeWithContentDescription("Refresh gift preview").performClick();waitTag("gift-preview-body")
        item("gift-preview-message").assertTextEquals("Write a note")
        gone.set(true);ui.onNodeWithContentDescription("Refresh gift preview").performClick()
        ui.waitUntil(12000){ui.onAllNodesWithText("Couldn’t load this page").fetchSemanticsNodes().isNotEmpty()}
        ui.onAllNodes(hasSetTextAction()).assertCountEquals(0);ui.onNodeWithTag("gift-preview-body").assertDoesNotExist()
    }
    @Test fun wrongOfferTemplateNeverRendersAnEditableGreeting() {
        ui.setContent { StudyTheme(true) { PublicGiftPreviewPage(choice,{}) { template(it.copy(slug="other")) } } }
        ui.waitUntil(12000){ui.onAllNodesWithText("Couldn’t load this page").fetchSemanticsNodes().isNotEmpty()}
        ui.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }
}
