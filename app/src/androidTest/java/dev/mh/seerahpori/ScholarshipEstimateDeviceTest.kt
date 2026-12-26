package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.text.NumberFormat
import java.util.Locale
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Ordinary Home entry; expected product and financial examples come from the public Give listing. */
@RunWith(AndroidJUnit4::class)
class ScholarshipEstimateDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun guestComparesTwoLiveEstimatedContributionsWithoutPaymentOrPersonalFields() {
        val page=PublicDiscovery.fetch(Site.SCHOLARSHIP)
        data class Offer(val slug:String,val title:String,val unit:Int)
        val offers=page.select("main .sch-products li.sch-card").map { card ->
            val a=card.select("a.sch-card__cta[href]").single()
            val price=card.select(".sch-card__price > span").last()!!.text()
            Offer(a.absUrl("href").substringAfterLast('/'),card.select(".gift-card__title").single().text(),
                price.removePrefix("৳").replace(",","").trim().map { it.digitToInt() }.joinToString("").toInt())
        }
        assertTrue("Two distinguishable public products required",offers.size>=2 && offers.map { it.unit }.distinct().size>=2)
        fun await(tag:String)=ui.waitUntil(35000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        val fmt=NumberFormat.getIntegerInstance(Locale.US)
        fun money(n:Int)="৳"+fmt.format(n.toLong())
        fun see(tag:String, value:String) {
            ui.onNodeWithTag("sch-estimate-body").performScrollToNode(hasTestTag(tag))
            ui.onNodeWithTag(tag).assertTextEquals(value)
        }
        fun tap(tag:String) {
            ui.onNodeWithTag("sch-estimate-body").performScrollToNode(hasTestTag(tag))
            ui.onNodeWithTag(tag).performScrollTo().assertIsEnabled().performClick()
        }
        fun input(n:String) {
            ui.onNodeWithTag("sch-estimate-body").performScrollToNode(hasTestTag("sch-estimate-input"))
            ui.onNodeWithTag("sch-estimate-input").performTextReplacement(n)
        }
        fun quote(people:Int,total:Int,remainder:Int){
            see("sch-estimate-people",fmt.format(people.toLong()))
            see("sch-estimate-total",money(total))
            if(remainder>0) see("sch-estimate-unused",money(remainder))
        }
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("Scholarships"))
        ui.onNodeWithText("Scholarships").performClick()
        await("public-discovery-list")
        for((i,offer) in offers.take(2).withIndex()){
            val list=ui.onNodeWithTag("public-discovery-list")
            list.performScrollToNode(hasText(offer.title))
            val selector="sch-estimate-open-"+offer.slug
            list.performScrollToNode(hasTestTag(selector)) // no such action on the unmodified app
            ui.onNodeWithTag(selector).assertIsEnabled().performClick()
            await("sch-estimate-body")
            see("sch-estimate-title",offer.title); see("sch-estimate-unit",money(offer.unit))
            quote(10,10*offer.unit,0)
            tap("sch-estimate-preset-5"); quote(5,5*offer.unit,0)
            tap("sch-estimate-custom"); input("৩"); quote(3,3*offer.unit,0)
            tap("sch-estimate-mode-amount"); input((offer.unit*2+50).toString())
            quote(2,2*offer.unit,50)
            input((offer.unit-1).toString()); quote(0,0,offer.unit-1)
            if(i==0) { input((offer.unit*501).toString()); quote(500,500*offer.unit,offer.unit) }
            tap("sch-estimate-mode-count")
            // No PII controls or submit buttons, and numeric edits are local to this offer.
            ui.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().also { assertTrue(it.size<=1) }
            ui.onNodeWithText("Pay").assertDoesNotExist()
            if(i==0) ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            else ui.onNodeWithTag("sch-estimate-back").performClick()
            await("public-discovery-list")
            InstrumentationRegistry.getInstrumentation().sendStatus(2,android.os.Bundle().apply {
                putString("stream","Native scholarship estimate ${offer.slug}: unit=${offer.unit}, custom 3=${3*offer.unit}, budget=${2*offer.unit+50} -> learners=2, total=${2*offer.unit}, unused=50; below minimum -> 0; returned to Give.\n")
            })
        }
        ui.onNodeWithText("Receive").performClick(); await("public-discovery-list")
        val receive=PublicDiscovery.fetch(Site.SCHOLARSHIP_APPLY).select("main .sch-products li.sch-card .gift-card__title").map { it.text() }
        assertTrue(receive.isNotEmpty())
        for(title in receive) {
            ui.onNodeWithTag("public-discovery-list").performScrollToNode(hasText(title))
            ui.onAllNodesWithText("Estimate a scholarship").assertCountEquals(0)
        }
    }
}
