package dev.mh.seerahpori

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The oracle is the publisher's public card HTML, not Android's card parser. No account or media. */
@RunWith(AndroidJUnit4::class)
class PublicCardSummaryDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private data class Published(val slug:String,val title:String,val description:String,val price:String,val original:String,val offer:String,val bundle:Boolean,val category:String?)
    @Test fun guestReadsPublisherSummariesBeforeOpeningDetailsAndReturnsToTheSameSearch() {
        val catalog=PublicCourses.fetch(Site.CATALOG)
        val published=catalog.select("main section.courses article.course-card").map { row ->
            val isBundle=row.hasClass("bundle-card")
            val link=row.select(if(isBundle) "a.course-card__link" else ".course-card__title a").single().absUrl("href")
            Published(link.substringAfterLast("/"),row.select(".course-card__title").single().text(),
                row.select(".course-card__body > p.course-card__desc").single().text(),
                row.select(".course-card__final").single().text(),
                row.selectFirst(".course-card__original")?.text().orEmpty(),
                row.selectFirst(if(isBundle) ".bundle-card__save" else ".course-card__badge")?.text().orEmpty(),isBundle,
                row.selectFirst(".course-card__category[href]")?.absUrl("href"))
        }
        // A changed publisher inventory is a new live fixture, not a passing proof for fewer cards.
        assertTrue("Expected to qualify at least three public ordinary cards",published.count { !it.bundle }>=3)
        assertTrue("No separately identified bundle to qualify",published.any { it.bundle })
        assertTrue(published.all { it.description.isNotBlank() && it.price.isNotBlank() })
        fun await(t:String)=ui.waitUntil(35000){ui.onAllNodesWithTag(t).fetchSemanticsNodes().isNotEmpty()}
        fun list()=ui.onNodeWithTag("public-course-list")
        fun query(title:String)=title.substringBeforeLast(' ',title)
        fun search(title:String) {
            list().performScrollToIndex(0)
            ui.onNodeWithTag("public-course-search").performTextReplacement(query(title))
        }
        fun read(row:Published) {
            val list=list()
            val which=hasTestTag("card-summary-"+row.slug)
            list.performScrollToNode(hasText(row.title))
            ui.onNodeWithText(row.title).assertExists()
            // Fail at the absent card description on baseline, not an unavailable publisher row.
            list.performScrollToNode(which)
            val short=ui.onNode(which).fetchSemanticsNode().config[SemanticsProperties.Text].single().text
            val toggle=ui.onNodeWithTag("card-summary-toggle-"+row.slug)
            if(short!=row.description) {
                assertTrue("Not a publisher prefix",short.endsWith("…") && row.description.startsWith(short.dropLast(1)))
                toggle.performScrollTo().assertHasClickAction().performClick()
                ui.onNode(which).assertTextEquals(row.description)
                toggle.performScrollTo().assertHasClickAction().performClick()
                ui.onNode(which).assertTextEquals(short)
            } else toggle.assertDoesNotExist()
            val commercial=listOfNotNull(row.price,
                row.original.takeIf { it.isNotEmpty() }?.let { "Previous price · "+it },
                row.offer.takeIf { it.isNotEmpty() })
            commercial.forEach { label -> list.performScrollToNode(hasText(label)); ui.onNodeWithText(label).assertExists() }
        }
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"))
        ui.onNodeWithText("All courses").performClick(); await("public-course-search")
        published.forEach { row -> search(row.title); read(row) }
        val sample=published.first { !it.bundle && it.category!=null && it.description.length>160 }
        search(sample.title)
        list().performScrollToNode(hasTestTag("card-summary-toggle-"+sample.slug))
        ui.onNodeWithTag("card-summary-toggle-"+sample.slug).performScrollTo().performClick()
        list().performScrollToNode(hasText("View details")); ui.onNodeWithText("View details").performScrollTo().performClick()
        await("public-course-detail")
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        await("public-course-list")
        list().performScrollToIndex(0); ui.onNodeWithTag("public-course-search").assertTextContains(query(sample.title))
        list().performScrollToNode(hasTestTag("card-summary-"+sample.slug))
        ui.onNodeWithTag("card-summary-"+sample.slug).assertTextEquals(sample.description)
        list().performScrollToIndex(0)
        val chip="course-filter-"+checkNotNull(sample.category).substringAfter("category=")
        ui.onNodeWithTag("course-category-nav").performScrollToNode(hasTestTag(chip))
        ui.onNodeWithTag(chip).performClick()
        ui.waitUntil(35000) { ui.onAllNodes(hasTestTag(chip) and isSelected()).fetchSemanticsNodes().isNotEmpty() }
        search(sample.title); read(sample)
        InstrumentationRegistry.getInstrumentation().sendStatus(2,android.os.Bundle().apply {
            putString("stream","Live catalog summaries: "+published.count { !it.bundle }+" ordinary / "+published.count { it.bundle }+
                " bundle(s), exact expanded text, compact prefix, current/previous prices and offers, detail Back and published category checked.\n")
        })
    }
}
