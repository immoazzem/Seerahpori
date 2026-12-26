package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*

/** Run the full tap and stale-content assertions on the platform, not a simulated UI thread.
 * Only the anonymous response is controlled; the readers and production UI are not mocked. */
internal fun checkCampaignBookRefresh(ui:AndroidComposeTestRule<*,ComponentActivity>) {
    val f=CampaignBookFixture
    val listed=f.info();val withdrawn=f.info(f.doc(scripts=""))
    val n=AtomicInteger();val urls=mutableListOf<String>()
    ui.setContent { StudyTheme(true) { PublicCampaignPage({},{urls.add(it)}) {
        if(n.getAndIncrement()<2) listed else withdrawn
    } } }
    fun await(tag:String)=ui.waitUntil(12000) { ui.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
    await("campaign-list")
    val row="campaign-book:"+f.title
    ui.onNodeWithTag("campaign-list").performScrollToNode(hasTestTag(row))
    ui.onNodeWithTag(row).performClick();await("campaign-book-detail")
    ui.onNodeWithTag("campaign-book-detail").performScrollToNode(hasText("Public description"))
    ui.onNodeWithText("Public description").assertIsDisplayed()
    ui.onNodeWithContentDescription("Refresh").performClick();await("campaign-book-unavailable")
    ui.onNodeWithText("Public description").assertDoesNotExist()
    ui.onNodeWithTag("campaign-book-detail").assertDoesNotExist()
    ui.runOnIdle { assertEquals(3,n.get());assertTrue(urls.isEmpty()) }
}

