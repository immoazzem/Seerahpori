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
class GiftCourseDetailsDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun realGuestReadsEachGiftsCourseAndReturnsWithoutOpeningGiftCheckout() {
        data class Source(val url:String,val title:String,val giftPrice:String)
        val offers=PublicDiscovery.fetch(Site.GIFT).select("main article.gift-offer").map { card ->
            val link=card.select("a.gift-offer__more[href]").single()
            assertEquals("বিস্তারিত দেখুন",link.text())
            val url=requireNotNull(PublicCourseRoutes.detail(link.attr("href")))
            require(url.startsWith(Site.CATALOG+"/"))
            Source(url,card.select(".gift-offer__title").single().text(),card.select(".gift-price__now").single().text())
        }
        assertTrue("Separate course products required",offers.size>=2 && offers.map { it.url }.toSet().size==offers.size)
        val listed=PublicCourses.fetch(Site.CATALOG).select("main article.course-card .course-card__title a[href]").map { PublicCourseRoutes.detail(it.attr("href")) }
        fun await(tag:String)=ui.waitUntil(35000) {ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        fun shelf()=ui.onNodeWithTag("public-discovery-list")
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("Gifts"))
        ui.onNodeWithText("Gifts").performClick();await("public-discovery-list")
        for((i,offer) in offers.withIndex()) {
            assertEquals(1,listed.count {it==offer.url})
            val source=PublicCourseDetails.fetch(offer.url)
            assertEquals(offer.title,source.select("main .course-head__title").single().text())
            val coursePrice=source.select("main .price-card .price-card__final").single().text()
            val slug=offer.url.substringAfterLast('/')
            val selector="gift-course-open-"+slug
            shelf().performScrollToNode(hasText(offer.title))
            shelf().performScrollToNode(hasTestTag(selector)) // original UI has only the separate gift preview
            ui.onNodeWithTag(selector).assertIsEnabled().performClick()
            await("public-course-detail")
            val details=ui.onNodeWithTag("public-course-detail")
            details.performScrollToNode(hasText(offer.title))
            details.performScrollToNode(hasText("Published price"))
            ui.onNodeWithText(coursePrice).assertExists()
            ui.onNodeWithTag("gift-preview-body").assertDoesNotExist()
            if(i==0) {
                ui.onNodeWithContentDescription("Refresh").performClick();await("public-course-detail")
                details.performScrollToNode(hasText(offer.title))
                ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            } else ui.onNodeWithContentDescription("Back").performClick()
            await("public-discovery-list")
            assertTrue("Back lost the chosen gift row",ui.onAllNodesWithTag(selector).fetchSemanticsNodes().isNotEmpty())
            shelf().performScrollToNode(hasTestTag("gift-preview-open-"+slug))
            ui.onNodeWithTag("gift-preview-open-"+slug).assertIsEnabled()
            InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply {
                putString("stream","Gifts → native course "+slug+" → Gifts: gift "+offer.giftPrice+", ordinary course "+coursePrice+"; no checkout.\n")
            })
        }
    }
}
