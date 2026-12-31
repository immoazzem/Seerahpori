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
class GiftDeliveryScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun homeShowsPublisherNotesAndRefreshWithdrawsThemWithoutOpeningCheckout() {
        val reads=AtomicInteger()
        val external=AtomicInteger()
        fun load(url:String):DiscoveryInfo {
            require(url==Site.GIFT)
            val gen=reads.incrementAndGet()
            // A unique visible course name witnesses completed rendering of each new generation.
            val rows=if(gen==1) "<ul class='gift-perks'>"+GiftDeliveryNotesTest.row("Notification","Synthetic delivery text")+"</ul>" else ""
            val doc=Jsoup.parse("""<main><section class="gift-hero"><h1 class="courses-hero__title">Shelf</h1>
                <p class="courses-hero__lead">Information</p></section><div class="gift-wrap"><ul class="gift-grid">
                <li><article class="gift-offer"><h3 class="gift-offer__title">Course $gen</h3>
                <span class="gift-price__now">৳১০</span></article></li></ul>$rows</div></main>""",url)
            return PublicDiscovery.parse(url,doc)
        }
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.incrementAndGet()},{},{_,_->},{},loadDiscovery=::load)
        } }
        fun shown(s:String)=ui.waitUntil(18000) { ui.onAllNodesWithText(s).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("Gifts"))
        ui.onNodeWithText("Gifts").performClick()
        shown("Course 1")
        ui.onNodeWithTag("public-discovery-list").performScrollToNode(hasText("Synthetic delivery text"))
        ui.onNodeWithText("Notification").assertIsDisplayed()
        ui.onNodeWithText("Synthetic delivery text").assertIsDisplayed()
        ui.onNodeWithContentDescription("Refresh").performClick()
        shown("Course 2")
        ui.onNodeWithText("Publisher’s gift delivery information").assertDoesNotExist()
        ui.onNodeWithText("Synthetic delivery text").assertDoesNotExist()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithTag("home-list").assertExists()
        ui.runOnIdle { assertEquals(2,reads.get()); assertEquals(0,external.get()) }
    }
}
