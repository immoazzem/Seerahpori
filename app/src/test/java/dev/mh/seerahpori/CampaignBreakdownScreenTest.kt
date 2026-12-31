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

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CampaignBreakdownScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun guestSeesPublishedLearnerCostThenRefreshRemovesOnlyTheWithdrawnBreakdown() {
        val f=BreakdownFixture;val c=f.c;val reads=AtomicInteger();val launches=AtomicInteger()
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{launches.incrementAndGet()},{},{_,_->},{},
                loadDiscovery={url->check(url==Site.SCHOLARSHIP);DiscoveryInfo(url,"Scholarship shelf","",listOf(DiscoveryCard(c.title,"",campaign=c)), emptyList())},
                readCampaignDocument={url->check(url==c.url);f.doc(if(reads.incrementAndGet()==1) f.block() else "")})
        } }
        fun tag(k:String)=ui.onNodeWithTag(k)
        fun await(k:String)=ui.waitUntil(18000){ui.onAllNodesWithTag(k).fetchSemanticsNodes().isNotEmpty()}
        tag("home-list").performScrollToNode(hasText("Scholarships"));ui.onNodeWithText("Scholarships").performClick()
        await("public-discovery-list");val open="campaign-open-seerah-shikkha"
        tag("public-discovery-list").performScrollToNode(hasTestTag(open));tag(open).performClick()
        await("campaign-preview")
        fun scroll(k:String)=tag("campaign-preview").performScrollToNode(hasTestTag(k))
        scroll("campaign-learner-cost");tag("campaign-learner-cost").assertTextEquals("Learner pays: ৳0")
        tag("campaign-regular-cost").assertTextEquals("Regular course price: ৳120")
        tag("campaign-scholarship-cost").assertTextEquals("Scholarship cost: ৳40")
        ui.onNodeWithContentDescription("Refresh").performClick()
        ui.waitUntil(18000){ reads.get()==2 && ui.onAllNodesWithTag("campaign-count-1").fetchSemanticsNodes().isNotEmpty() }
        // Starting at the top, look for the first element after the optional breakdown.
        tag("campaign-preview").performScrollToIndex(0);ui.onNodeWithText(c.title).assertExists();tag("campaign-learner-cost").assertDoesNotExist()
        scroll("campaign-count-5")
        tag("campaign-count-5").performClick();scroll("campaign-donor");tag("campaign-donor").assertTextEquals("Your share: ৳85")
        ui.onNodeWithContentDescription("Back").performClick();await("public-discovery-list")
        ui.onNodeWithContentDescription("Back").performClick();await("home-list")
        assertEquals(2,reads.get());assertEquals(0,launches.get())
    }
}
