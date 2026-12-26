package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class) @Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CampaignBookDetailScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val f=CampaignBookFixture
    private fun await(tag:String)=ui.waitUntil(12000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()}
    private fun clickRow() {
        await("campaign-list")
        val tag="campaign-book:"+f.title
        ui.onNodeWithTag("campaign-list").performScrollToNode(hasTestTag(tag));ui.onNodeWithTag(tag).performClick()
    }

    @Test fun publicDetailsAreReadOnlyAndBackRestoresTheCampaign() {
        val calls=mutableListOf<String>()
        ui.setContent { StudyTheme(true) { PublicCampaignPage({},{calls.add(it)}) { f.info() } } }
        clickRow();await("campaign-book-detail")
        ui.onNodeWithTag("campaign-book-title").assertTextEquals(f.title)
        val list=ui.onNodeWithTag("campaign-book-detail")
        for(value in listOf("A short guide","Public description","Published highlight","Published heading","A public biography")) {
            list.performScrollToNode(hasText(value,substring=true))
            ui.onNodeWithText(value,substring=true).assertIsDisplayed()
        }
        ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
        await("campaign-list");ui.onNodeWithTag("campaign-book:"+f.title).assertIsDisplayed()
        ui.runOnIdle { assertTrue(calls.isEmpty()) }
    }

    @Test fun refreshWithdrawsAnAlreadyOpenBookInsteadOfShowingItsPreviousDescription() {
        val n=AtomicInteger();val urls=mutableListOf<String>()
        ui.setContent { StudyTheme(true) { PublicCampaignPage({},{urls.add(it)}) {
            if(n.getAndIncrement()<2) f.info() else f.info(f.doc(scripts=""))
        } } }
        clickRow();await("campaign-book-detail")
        ui.onNodeWithTag("campaign-book-detail").performScrollToNode(hasText("Public description"))
        ui.onNodeWithText("Public description").assertIsDisplayed()
        ui.onNodeWithContentDescription("Refresh").performClick();await("campaign-book-unavailable")
        ui.onNodeWithText("Public description").assertDoesNotExist()
        ui.onNodeWithTag("campaign-book-detail").assertDoesNotExist()
        ui.runOnIdle { assertTrue(urls.isEmpty()) }
    }

    @Test fun withdrawnControlAndReusedTitleNeverOpenOrKeepOldMetadata() {
        val sequence=AtomicInteger(); val urls=mutableListOf<String>()
        val source={ when (sequence.getAndIncrement()) {
            0 -> f.info()
            1 -> f.info(f.doc(scripts=f.script(f.frame(org.json.JSONArray().put(f.obj().put("id","00000000-0000-4000-8000-000000000099"))))))
            else -> f.info(f.doc(rows=f.card().replace("aria-haspopup=\"dialog\"","disabled")))
        } }
        ui.setContent { StudyTheme(true) { PublicCampaignPage({},{urls.add(it)},source) } }
        clickRow();await("campaign-book-unavailable");ui.onNodeWithTag("campaign-book-detail").assertDoesNotExist()
        ui.onNodeWithContentDescription("Back to campaign").performClick();await("campaign-list")
        ui.onNodeWithTag("campaign-list").performScrollToNode(hasText(f.title))
        ui.onNodeWithText(f.title).assertHasNoClickAction()
        ui.runOnIdle { assertTrue(urls.isEmpty()) }
    }
}

