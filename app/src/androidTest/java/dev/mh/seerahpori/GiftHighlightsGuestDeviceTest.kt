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
class GiftHighlightsGuestDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun realGuestReadsThePublishersTopicsForEachGiftAndReturnsToHome() {
        data class Offer(val slug:String,val title:String,val topics:List<String>)
        // An independent shelf-only read, never a gift-card preview or purchase.
        val source=PublicDiscovery.fetch(Site.GIFT)
        assertEquals(Site.GIFT,source.location())
        val offers=source.select("main .gift-wrap > ul.gift-grid > li > article.gift-offer").map { card ->
            val url=requireNotNull(PublicCourseRoutes.detail(card.select("a.gift-offer__more").single().attr("href")))
            val topics=card.select("div.gift-offer__body > ul.gift-points > li").map { it.ownText() }
            Offer(url.substringAfterLast('/'),card.select("h3.gift-offer__title").single().text(),topics)
        }
        assertTrue(offers.size>=2);assertEquals(offers.size,offers.map {it.slug}.distinct().size)
        assertTrue(offers.all { it.topics.isNotEmpty() && it.topics.none(String::isBlank) })
        fun n(tag:String)=ui.onNodeWithTag(tag)
        fun await(tag:String)=ui.waitUntil(35000) {
            ui.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()
        }
        fun shelf()=n("public-discovery-list")
        fun scroll(tag:String)=shelf().performScrollToNode(hasTestTag(tag))
        n("home-list").performScrollToNode(hasText("Gifts"));ui.onNodeWithText("Gifts").performClick()
        await("public-discovery-list")
        offers.forEach { offer ->
            val toggle="gift-topics-toggle-"+offer.slug
            val prefix="gift-topic-"+offer.slug+"-"
            shelf().performScrollToNode(hasText(offer.title));scroll(toggle)
            n(prefix+"0").assertDoesNotExist();n(toggle).assertIsEnabled().performClick()
            offer.topics.forEachIndexed { i,line -> scroll(prefix+i);n(prefix+i).assertTextEquals(line) }
            n(prefix+offer.topics.size).assertDoesNotExist()
            scroll(toggle);n(toggle).performClick();n(prefix+"0").assertDoesNotExist()
            scroll("gift-course-open-"+offer.slug);n("gift-course-open-"+offer.slug).assertIsEnabled()
            scroll("gift-preview-open-"+offer.slug);n("gift-preview-open-"+offer.slug).assertIsEnabled()
            InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply {
                putString("stream","Gift shelf "+offer.slug+": "+offer.topics.size+" exact independent source rows; collapsed, Details and Gift Preview retained.\n")
            })
        }
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        await("home-list");n("public-discovery-list").assertDoesNotExist()
    }
}
