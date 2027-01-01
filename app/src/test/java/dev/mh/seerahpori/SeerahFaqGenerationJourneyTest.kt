package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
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
class SeerahFaqGenerationJourneyTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()

    @Test fun guestReadsRevisedThenWithdrawnAnswersWithoutLosingTheSharePreview() {
        val choice=BreakdownFixture.c
        val shelves=AtomicInteger()
        val reads=AtomicInteger()
        val returns=AtomicInteger()
        val external=AtomicInteger()
        val heading="দাতাদের সাধারণ প্রশ্ন"
        val qa="campaign-faq-question-0"
        val qb="campaign-faq-question-1"
        val aa="campaign-faq-answer-0"
        val ab="campaign-faq-answer-1"
        val list="campaign-preview"
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.incrementAndGet()},{},{_,_->},{},
                loadDiscovery={ url->
                    check(url==Site.SCHOLARSHIP)
                    shelves.incrementAndGet()
                    DiscoveryInfo(url,"Scholarship shelf","",listOf(DiscoveryCard(choice.title,"",campaign=choice)),emptyList())
                },
                readCampaignDocument={ url->
                    check(url==choice.url)
                    val n=reads.incrementAndGet()
                    check(n in 1..3)
                    val faq=CampaignFaqFixture.main()
                    if(n==2){
                        faq.select(".faq__answer").first()!!.text("Revised public answer A")
                        faq.select("details").last()!!.remove()
                    }
                    if(n==3) faq.select(".faq").remove()
                    // The independent, valid regular price identifies the document actually on screen.
                    val price=listOf("৳১২১","৳১২২","৳১২৩")[n-1]
                    BreakdownFixture.doc(BreakdownFixture.block().replace("৳১২০",price)+faq.html()).also {
                        returns.incrementAndGet()
                    }
                })
        } }
        fun tag(k:String)=ui.onNodeWithTag(k)
        fun one(k:String)=ui.onAllNodesWithTag(k).fetchSemanticsNodes(atLeastOneRootRequired=false).size==1
        fun await(k:String)=ui.waitUntil(18000){one(k)}
        fun scroll(k:String){tag(list).performScrollToNode(hasTestTag(k))}
        fun witness(n:Int) {
            val value="Regular course price: ৳"+(120+n)
            // Do not gate on a loader counter before querying the rendered semantics.
            ui.waitUntil(18000){ui.onAllNodesWithText(value).fetchSemanticsNodes(atLeastOneRootRequired=false).size==1}
            tag("campaign-regular-cost").assertTextEquals(value).assertIsDisplayed()
            assertEquals(n,reads.get());assertEquals(n,returns.get())
            println("FAQ_GENERATION rendered=$n regular="+(120+n)+" detail="+reads.get()+"/"+returns.get())
        }
        // An absent semantics node at one position says nothing about an offscreen lazy item.
        // Start at the top, check overlapping viewports, and fail closed if scrolling stalls.
        fun scanPreview(generation:Int, inspect:()->Unit):Int {
            tag(list).performScrollToIndex(0)
            ui.waitForIdle()
            val price="Regular course price: ৳"+(120+generation)
            tag("campaign-regular-cost").assertTextEquals(price)
            fun offset():Pair<Float,Float> {
                val range=tag(list).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]
                return range.value() to range.maxValue()
            }
            var samples=0
            while(true) {
                samples++;assertTrue("bounded exhaustive list scan",samples<=64)
                inspect()
                val (y,max)=offset()
                if(y>=max) break
                val step=tag(list).fetchSemanticsNode().boundsInRoot.height/3f
                assertTrue(step>0f)
                tag(list).performSemanticsAction(SemanticsActions.ScrollBy){it(0f,step)}
                ui.waitForIdle()
                assertTrue("must advance, not mistake a stuck list for its end",offset().first>y)
            }
            return samples
        }
        tag("home-list").performScrollToNode(hasText("Scholarships"))
        ui.onNodeWithText("Scholarships").performClick();await("public-discovery-list")
        ui.onNodeWithText("Give").assertExists()
        val open="campaign-open-seerah-shikkha"
        tag("public-discovery-list").performScrollToNode(hasTestTag(open));tag(open).performClick()
        witness(1)
        scroll(aa);tag(aa).assertTextEquals("Sample answer A").assertIsDisplayed()
        scroll(qb);tag(qb).assertTextContains("Sample question B",substring=true).assertIsDisplayed()
        tag(qb).performClick()
        scroll(ab);tag(ab).assertTextEquals("Sample answer B").assertIsDisplayed()
        scroll(qa);tag(qa).assertTextContains("Sample question A  +")
        tag(aa).assertDoesNotExist()
        ui.onNodeWithContentDescription("Refresh").performClick()
        witness(2)
        scroll(aa);tag(aa).assertTextEquals("Revised public answer A").assertIsDisplayed()
        // The second document drops B but keeps A. A question can go stale with its answer
        // collapsed, so check the question itself, not just its hidden answer or old ordinal.
        var sawRevisedA=false
        val revisedSamples=scanPreview(2) {
            ui.onNodeWithTag(qb,useUnmergedTree=true).assertDoesNotExist()
            ui.onNodeWithTag(ab,useUnmergedTree=true).assertDoesNotExist()
            for(label in listOf("Sample question B","Sample answer B","Sample answer A"))
                ui.onNodeWithText(label,substring=true,useUnmergedTree=true).assertDoesNotExist()
            if(one(aa)) {
                tag(aa).assertTextEquals("Revised public answer A")
                sawRevisedA=true
            }
        }
        assertTrue("the scan must encounter the remaining FAQ",sawRevisedA)
        assertEquals(2,reads.get());assertEquals(2,returns.get())
        println("FAQ_REVISED end-of-list samples=$revisedSamples remaining=A removed=B")
        scroll("campaign-count-5");tag("campaign-count-5").performClick()
        scroll("campaign-donor");tag("campaign-donor").assertTextEquals("Your share: ৳85")
        ui.onNodeWithContentDescription("Refresh").performClick()
        witness(3)
        scroll("campaign-donor");tag("campaign-donor").assertTextEquals("Your share: ৳17")
        tag("campaign-publisher").assertTextEquals("Publisher share: ৳23")
        val samples=scanPreview(3) {
            for(k in listOf(qa,qb,aa,ab)) tag(k).assertDoesNotExist()
            for(label in listOf(heading,"Sample answer A","Sample answer B","Revised public answer A"))
                ui.onNodeWithText(label).assertDoesNotExist()
        }
        ui.onNodeWithText("Preview of the published presets only",substring=true).assertIsDisplayed()
        println("FAQ_WITHDRAWAL end-of-list samples=$samples donor=17 publisher=23")
        scroll("campaign-count-5");tag("campaign-count-5").performClick()
        scroll("campaign-donor");tag("campaign-donor").assertTextEquals("Your share: ৳85")
        ui.onNodeWithContentDescription("Back").performClick();await("public-discovery-list")
        ui.onNodeWithText("Give").assertExists()
        ui.onNodeWithContentDescription("Back").performClick();await("home-list")
        assertEquals(3,reads.get());assertEquals(3,returns.get());assertEquals(0,external.get())
        println("FAQ_BACK home=true shelves="+shelves.get()+" detail=3/3 external=0")
    }
}
