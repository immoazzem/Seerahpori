package dev.mh.seerahpori

import android.os.Bundle
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OrdinaryCourseOfferDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun ordinaryCoursesShowOnlyTheirOwnPublishedDeadlineAndBackRestoresSearch() {
        val actual=PublicCourseCategories.load(Site.CATALOG).items.filterNot { it.bundle }
        assertTrue("An ordinary catalog is required",actual.isNotEmpty())
        var timed=0
        var untimed=0
        fun wait(tag:String)=ui.waitUntil(35000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        fun report(message:String)=InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply { putString("stream",message+"\n") })
        val details=ui.onNodeWithTag("public-course-detail")
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"));ui.onNodeWithText("All courses").performClick()
        wait("public-course-search")
        for(item in actual) {
            val doc=PublicCourseDetails.fetch(item.url)
            val card=doc.select("main > .course-layout > aside.course-aside > .price-card").single()
            val nodes=card.select(".offer-timer--card > time[datetime]")
            val expected=nodes.singleOrNull()?.attr("datetime")?.let(Instant::parse)
            if(expected!=null) {
                val sticky=doc.select(".enroll-bar .offer-timer--inline > time[datetime]").map { Instant.parse(it.attr("datetime")) }
                assertTrue(sticky.size<=1 && sticky.all {it==expected})
                timed++
            } else { assertTrue(nodes.isEmpty());untimed++ }
            val current=card.select(".price-card__final").single().text()
            val filter=ui.onNodeWithTag("public-course-search")
            filter.performTextClearance();filter.performTextInput(item.title)
            val list=ui.onNodeWithTag("public-course-list")
            list.performScrollToNode(hasText("View details"));ui.onNodeWithText("View details").performClick()
            wait("public-course-detail");details.performScrollToNode(hasText("Published price"))
            if(expected==null) {
                ui.onNodeWithTag("course-offer-deadline").assertDoesNotExist()
                ui.onNodeWithText(current).assertExists()
            } else {
                val formatted=DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm",Locale.ENGLISH).withZone(ZoneId.of("Asia/Dhaka")).format(expected)
                details.performScrollToNode(hasTestTag("course-offer-deadline"))
                ui.onNodeWithTag("course-offer-deadline").assertTextContains(formatted,substring=true).assertTextContains("Bangladesh",substring=true)
                if(Instant.now()<expected) {
                    ui.onNodeWithTag("course-offer-left").assertExists();ui.onNodeWithText(current).assertExists()
                } else ui.onNodeWithTag("course-offer-expired").assertExists()
            }
            ui.activityRule.scenario.onActivity {it.onBackPressedDispatcher.onBackPressed()};wait("public-course-search")
            filter.assertTextContains(item.title)
            report(item.url.substringAfterLast('/')+": fee-card deadline="+(expected?.toString()?:"none")+"; native reader and Back matched")
        }
        assertTrue("Need at least one actually advertised ordinary timer",timed>0)
        report("Ordinary course offers: "+timed+" timed, "+untimed+" without timer. No checkout or campaign read.")
    }
}
