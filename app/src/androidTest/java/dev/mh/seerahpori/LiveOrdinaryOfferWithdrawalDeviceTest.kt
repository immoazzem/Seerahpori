package dev.mh.seerahpori

import android.os.Bundle
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith

/** Dated live observation, not a permanent catalog contract. An actual publisher change invalidates
 * this checkpoint rather than silently swapping the fixture. No page bodies or media are logged. */
@RunWith(AndroidJUnit4::class)
class LiveOrdinaryOfferWithdrawalDeviceTest {
    private val ui=createAndroidComposeRule<MainActivity>()
    @get:Rule val launch:TestRule=RuleChain.outerRule(object:ExternalResource(){
        override fun before(){
            StudyStore(InstrumentationRegistry.getInstrumentation().targetContext).english=true
        }
    }).around(ui)
    private val cutoff=Instant.parse("2026-12-28T14:04:00Z")
    private val otherEnd=Instant.parse("2027-01-05T23:00:00Z")
    private data class Receipt(val now:String,val age:String?,val price:String,val previous:String,val saving:String)
    private fun visible(el:Element):Boolean=(listOf(el)+el.parents()).none { node ->
        val css=node.attr("style").lowercase().replace(" ","")
        node.hasAttr("hidden") || node.hasAttr("inert") || node.attr("aria-hidden").equals("true",true) ||
            node.classNames().any { it in setOf("hidden","is-hidden","invisible","d-none","visually-hidden","sr-only") } ||
            "display:none" in css || "visibility:hidden" in css
    }
    private fun record(message:String)=InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply {
        putString("stream",message+"\n")
    })
    /** An independent anonymous observation, separate from MainActivity's own production load. */
    private fun witness(url:String,timed:Boolean):Receipt {
        val response=Jsoup.connect(url).followRedirects(false).timeout(20000).maxBodySize(2*1024*1024)
            .header("Accept","text/html").header("Cache-Control","no-cache")
            .userAgent("Seerahpori Study/0.5 public discovery").execute()
        assertEquals(200,response.statusCode());assertEquals(url,response.url().toExternalForm())
        val date=checkNotNull(response.header("Date"))
        val age=response.header("Age")
        val server=ZonedDateTime.parse(date,DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
        val seconds=age?.toLong() ?: 0L
        assertTrue("Nonnegative HTTP Age required",seconds>=0)
        val at=server.plusSeconds(seconds)
        assertTrue("A post-cutoff first-party receipt is required",server>=cutoff && at<otherEnd)
        assertTrue("First-party receipt is not contemporaneous",Duration.between(at,Instant.now()).abs().toMinutes()<10)
        val d=response.parse()
        assertEquals(url,d.select("head link[rel=canonical]").single().absUrl("href"))
        val card=d.select("main > .course-layout > aside.course-aside > .price-card").single()
        val sticky=d.select(".page > .enroll-bar").single()
        assertTrue("Both published price areas must be visible",visible(card) && visible(sticky))
        fun field(root:Element,selector:String):String {
            val el=root.select(selector).single()
            assertTrue("Missing visible "+selector,visible(el));return el.text()
        }
        val price=field(card,".price-card__price > .price-card__final")
        val previous=field(card,".price-card__original")
        val saving=field(card,".price-card__save")
        assertEquals(price,field(sticky,".enroll-bar__final"))
        fun digits(s:String)=s.filter { it in '০'..'৯' }
        assertEquals(if(timed) "৫০০" else "৮৭০",digits(price))
        assertEquals(if(timed) "২৫০০" else "১৫০০",digits(previous))
        assertEquals(if(timed) "২০০০৮০" else "৬৩০৪২",digits(saving))
        val hint=".offer-timer, .offer-timer--card, .offer-timer--inline, .offer-timer__units, .offer-timer__inline-time"
        for((area,selector) in listOf(card to ".offer-timer--card > time.offer-timer__units[datetime]",
            sticky to ".offer-timer--inline > time.offer-timer__inline-time[datetime]")){
            if(timed){
                val time=area.select(selector).single()
                assertTrue(visible(time));assertEquals(otherEnd,Instant.parse(time.attr("datetime")))
            } else {
                assertTrue("Withdrawal changed: publisher still supplies a timing control",area.select(hint+", time[datetime]").isEmpty())
            }
        }
        return Receipt(date,age,price,previous,saving)
    }

    @Test fun realTimedControlThenWithdrawnQuranFeeInTheSameGuestReader() {
        fun wait(tag:String)=ui.waitUntil(35000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        val all=PublicCourseCategories.load(Site.CATALOG).items.filterNot {it.bundle}
        val details=ui.onNodeWithTag("public-course-detail")
        val filter=ui.onNodeWithTag("public-course-search")
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"));ui.onNodeWithText("All courses").performClick()
        wait("public-course-search")
        for((slug,timed) in listOf("seerah-shikkha" to true,"quran-shikhi" to false)){
            val url=Site.CATALOG+"/"+slug
            val course=all.single {it.url==url}
            val read=witness(url,timed)
            filter.performTextClearance();filter.performTextInput(course.title)
            ui.onNodeWithTag("public-course-list").performScrollToNode(hasText("View details"))
            ui.onNodeWithText("View details").performClick();wait("public-course-detail")
            details.performScrollToNode(hasText("Published price"))
            ui.onNodeWithText(read.price).assertExists()
            ui.onNodeWithText("Previous price · "+read.previous).assertExists()
            ui.onNodeWithText(read.saving).assertExists()
            if(timed){
                ui.onNodeWithTag("course-offer-deadline").assertTextContains("06 Jan 2027, 05:00:00",substring=true)
                ui.onNodeWithTag("course-offer-left").assertExists()
            } else {
                for(tag in listOf("course-offer-deadline","course-offer-left","course-offer-expired","course-offer-unverified")){
                    ui.onNodeWithTag(tag).assertDoesNotExist()
                }
                ui.onNodeWithText("৳৫০০").assertDoesNotExist()
            }
            ui.activityRule.scenario.onActivity {it.onBackPressedDispatcher.onBackPressed()}
            wait("public-course-search");filter.assertTextContains(course.title)
            record(slug+" HTTP Date="+read.now+" Age="+(read.age ?: "absent")+"; public card/sticky and native fee="+read.price+
                "; previous="+read.previous+"; saving="+read.saving+"; native offer="+(if(timed) otherEnd.toString() else "untimed, no expired/unknown/old promotional fee")+
                "; Back restored selected search.")
        }
    }
}
