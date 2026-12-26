package dev.mh.seerahpori

import android.os.Bundle
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PublicGiftCardDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun guestDraftsACardForTheSelectedPublicOfferWithoutSendingOrCarryingItForward() {
        data class Offer(val slug:String,val title:String,val price:String)
        val offers=PublicDiscovery.fetch(Site.GIFT).select("main article.gift-offer").map {
            Offer(it.select("a.gift-offer__more[href]").single().attr("href").substringAfterLast('/'),
                it.select(".gift-offer__title").single().text(),it.select(".gift-price__now").single().text())
        }
        assertTrue("Separate public course cards required",offers.size>=2 && offers.map { it.slug }.distinct().size==offers.size)
        fun await(tag:String)=ui.waitUntil(35000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        fun giftList()=ui.onNodeWithTag("public-discovery-list")
        fun cardList()=ui.onNodeWithTag("gift-preview-body")
        fun field(tag:String):SemanticsNodeInteraction {
            cardList().performScrollToNode(hasTestTag(tag));return ui.onNodeWithTag(tag)
        }
        val previewMessage="শুভ পাঠ 📚"
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("Gifts"));ui.onNodeWithText("Gifts").performClick()
        await("public-discovery-list")
        for((index,offer) in offers.withIndex()) {
            giftList().performScrollToNode(hasText(offer.title))
            val selector="gift-preview-open-"+offer.slug
            giftList().performScrollToNode(hasTestTag(selector)) // red on the old public Gifts page
            ui.onNodeWithTag(selector).assertIsEnabled().performClick()
            await("gift-preview-body")
            field("gift-preview-title").assertTextEquals(offer.title)
            field("gift-preview-price").assertTextEquals(offer.price)
            field("gift-preview-count").assertTextEquals("0/300")
            field("gift-preview-message").assertTextEquals("আপনার শুভেচ্ছা বার্তা এখানে দেখা যাবে।")
            if(index==0) {
                field("gift-preview-editor").performTextReplacement("  "+previewMessage+"  ")
                field("gift-preview-message").assertTextEquals(previewMessage)
                field("gift-preview-count").assertTextEquals((previewMessage.length+4).toString()+"/300")
                val edge="ক".repeat(298)+"📚"
                field("gift-preview-editor").performTextReplacement(edge+"X")
                field("gift-preview-count").assertTextEquals("300/300");field("gift-preview-message").assertTextEquals(edge)
                field("gift-preview-editor").performTextReplacement("X"+edge)
                field("gift-preview-message").assertTextEquals(edge)
                field("gift-preview-editor").performTextClearance()
                field("gift-preview-message").assertTextEquals("আপনার শুভেচ্ছা বার্তা এখানে দেখা যাবে।")
                field("gift-preview-editor").performTextReplacement(previewMessage)
                ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            } else ui.onNodeWithTag("gift-preview-back").performClick()
            await("public-discovery-list")
            assertTrue(ui.onAllNodesWithTag("gift-preview-editor").fetchSemanticsNodes().isEmpty())
            InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply {
                putString("stream","Verified public gift "+offer.slug+" at "+offer.price+
                    ": new greeting starts empty; native draft only; Back to Gifts.\n")
            })
        }
    }
}
