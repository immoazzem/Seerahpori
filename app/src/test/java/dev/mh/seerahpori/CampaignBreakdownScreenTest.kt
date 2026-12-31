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
    @Test fun originalCounterFirstObservation() = journey(true)
    @Test fun guestRefreshWithdrawsBreakdownAndPreservesPreset() = journey(false)

    private fun journey(counterFirst:Boolean) {
        val f=BreakdownFixture
        val c=f.c
        val starts=AtomicInteger()
        val returns=AtomicInteger()
        val launches=AtomicInteger()
        val tapTime=java.util.concurrent.atomic.AtomicLong()
        fun since(t:Long)=(System.nanoTime()-t)/1_000_000L
        fun mark(stage:String, details:String="") {
            println("SCH_REFRESH control=$counterFirst stage=$stage msAfterTap="+
                (if(tapTime.get()==0L) -1L else since(tapTime.get()))+
                " docStarts="+starts.get()+" docReturns="+returns.get()+" external="+launches.get()+" "+details)
        }
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{launches.incrementAndGet()},{},{_,_->},{},
                loadDiscovery={url->check(url==Site.SCHOLARSHIP);DiscoveryInfo(url,"Scholarship shelf","",listOf(DiscoveryCard(c.title,"",campaign=c)), emptyList())},
                readCampaignDocument={url->
                    check(url==c.url)
                    val n=starts.incrementAndGet()
                    mark("document-start","generation=$n")
                    check(n in 1..2)
                    f.doc(if(n==1) f.block() else "").also {
                        returns.incrementAndGet()
                        mark("document-return","generation=$n")
                    }
                })
        } }
        fun tag(k:String)=ui.onNodeWithTag(k)
        fun count(k:String)=ui.onAllNodesWithTag(k).fetchSemanticsNodes(atLeastOneRootRequired=false).size
        fun await(k:String)=ui.waitUntil(18000){count(k)==1}
        tag("home-list").performScrollToNode(hasText("Scholarships"))
        ui.onNodeWithText("Scholarships").performClick()
        await("public-discovery-list")
        val open="campaign-open-seerah-shikkha"
        ui.onNodeWithText("Give").assertExists()
        tag("public-discovery-list").performScrollToNode(hasTestTag(open)); tag(open).performClick()
        await("campaign-preview")
        fun scroll(k:String)=tag("campaign-preview").performScrollToNode(hasTestTag(k))
        scroll("campaign-learner-cost"); tag("campaign-learner-cost").assertTextEquals("Learner pays: ৳0")
        tag("campaign-regular-cost").assertTextEquals("Regular course price: ৳120")
        tag("campaign-scholarship-cost").assertTextEquals("Scholarship cost: ৳40")
        assertEquals(1,starts.get()); assertEquals(1,returns.get())
        tapTime.set(System.nanoTime())
        ui.onNodeWithContentDescription("Refresh").performClick()
        mark("tap-returned")
        var oldQueries=0
        if(counterFirst) {
            val before=System.nanoTime()
            try {
                ui.waitUntil(18000) { starts.get()==2 && run { oldQueries++; count("campaign-count-1")>0 } }
                mark("historical-met","waitMs="+since(before)+" presetQueries=$oldQueries")
            } catch(t:ComposeTimeoutException) {
                // Capture the old predicate before touching the tree. No retry or second tap.
                mark("historical-expired","waitMs="+since(before)+" presetQueries=$oldQueries")
            }
        }
        var samples=0; var presets=-1; var learners=-1; var titles=-1
        val before=System.nanoTime()
        try {
            ui.waitUntil(18000) {
                samples++
                presets=count("campaign-count-1")
                learners=count("campaign-learner-cost")
                titles=ui.onAllNodesWithText(c.title).fetchSemanticsNodes(atLeastOneRootRequired=false).size
                presets==1 && titles==1 && learners==0 && starts.get()==2 && returns.get()==2
            }
        } finally {
            mark("tree-observed","waitMs="+since(before)+" samples=$samples presets=$presets titles=$titles learnerLines=$learners")
        }
        // Prove absence inside the same rendered summary item, not offscreen in a lazy list.
        tag("campaign-preview").performScrollToIndex(0)
        ui.onNodeWithText(c.title).assertIsDisplayed()
        ui.onNodeWithText("Your share per learner: ৳17").assertExists()
        ui.onNodeWithText("Publisher share per learner: ৳23").assertExists()
        ui.onNodeWithText("Cost for one learner").assertDoesNotExist()
        for(k in listOf("campaign-regular-cost","campaign-scholarship-cost","campaign-learner-cost"))
            tag(k).assertDoesNotExist()
        scroll("campaign-count-5"); tag("campaign-count-5").performClick()
        scroll("campaign-donor"); tag("campaign-donor").assertTextEquals("Your share: ৳85")
        tag("campaign-publisher").assertTextEquals("Publisher share: ৳115")
        mark("five-learner-preset-verified","donor=85 publisher=115")
        ui.onNodeWithContentDescription("Back").performClick(); await("public-discovery-list")
        ui.onNodeWithText("Give").assertExists()
        tag("public-discovery-list").performScrollToNode(hasTestTag(open)); tag(open).assertExists()
        ui.onNodeWithContentDescription("Back").performClick(); await("home-list")
        assertEquals(2,starts.get()); assertEquals(2,returns.get()); assertEquals(0,launches.get())
        mark("give-and-home-verified")
    }
}
