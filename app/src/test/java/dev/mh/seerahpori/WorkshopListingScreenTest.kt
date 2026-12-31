package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WorkshopListingScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun homeRefreshDistinguishesAnUnconfirmedScheduleAndRecovers() {
        val reads=AtomicInteger()
        val external=AtomicInteger()
        fun load(url:String):DiscoveryInfo {
            require(url==Site.WORKSHOPS)
            val gen=reads.incrementAndGet()
            val doc=Jsoup.parse(WorkshopListingTest.page("LIST"),url)
            if(gen==2) doc.selectFirst(".courses-empty")!!.attr("hidden","")
            if(gen==3) doc.selectFirst(".courses-empty__title")!!.text("New publisher notice")
            return PublicDiscovery.parse(url,doc)
        }
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.incrementAndGet()},{},{_,_->},{},loadDiscovery=::load)
        } }
        fun shown(s:String)=ui.waitUntil(18000) { ui.onAllNodesWithText(s).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("Workshops"))
        ui.onNodeWithText("Workshops").performClick()
        shown("None announced")
        ui.onNodeWithText("Check later").assertIsDisplayed()
        ui.onNodeWithContentDescription("Refresh").performClick()
        val unknown="Current workshop listings couldn’t be verified"
        shown(unknown)
        ui.onNodeWithText("None announced").assertDoesNotExist()
        ui.onNodeWithText("Check later").assertDoesNotExist()
        ui.onNodeWithTag("discovery-official").assertExists()
        ui.onNodeWithContentDescription("Refresh").performClick()
        shown("New publisher notice")
        ui.onNodeWithText(unknown).assertDoesNotExist()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithTag("home-list").assertExists()
        ui.runOnIdle { assertEquals(3,reads.get()); assertEquals(0,external.get()) }
    }
}
