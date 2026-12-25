package dev.mh.seerahpori

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Compare two independent current public sources. GET one catalogued offer, not a reader or an order.
 * No book labels, text, private addresses or account information are logged. */
@RunWith(AndroidJUnit4::class)
class PublicBundleBookLiveDeviceTest {
    @Test fun advertisedBookDestinationsMatchPublicBundleAndCatalog() {
        val url=PublicCampaign.BUNDLE
        val page=PublicCourseDetails.fetch(url)
        val advertised=page.select("main a.bundle-book[href]").mapNotNull {
            PublicBookRoutes.detail(it.attr("href"))
        }.distinct()
        val detail=PublicCourseDetails.parse(url,page)
        // Independently read the two source-labelled sections only; list rows and price cards are not prose.
        val expected=page.select("main .course-main > section.course-block").mapNotNull { section ->
            val key=section.attr("aria-labelledby")
            if(key !in setOf("about-heading","includes-heading")) return@mapNotNull null
            val title=page.select("main .course-main > section[aria-labelledby=$key] > h2.course-block__title#$key")
                .singleOrNull()?.text()
                ?: return@mapNotNull null
            val paragraphs=page.select("main .course-main > section[aria-labelledby=$key] > p.course-block__text")
                .map { it.text() }.filter(String::isNotBlank)
            if(title.isBlank() || paragraphs.isEmpty()) null else PublicBundleIntro(title,paragraphs,key=="includes-heading")
        }
        assertEquals("Two independently named public bundle sections expected on this QA sample",2,expected.size)
        assertEquals(setOf(false,true),expected.map{it.introducesItems}.toSet())
        assertEquals(expected,detail.bundleIntros)
        assertEquals(page.selectFirst("main .price-card .price-card__final")?.text().orEmpty(),detail.price)
        // Independent observation: inspect the public price-card DOM, without operating any control.
        val officialToggle=page.select("main aside.course-aside .price-card .enroll__coupon > button[type=button]")
            .singleOrNull { it.ownText()=="কুপন কোড আছে?" }
        assertNotNull("Expected the provider's visible coupon entry on the public sample",officialToggle)
        assertTrue(detail.hasPublishedCouponEntry)
        assertEquals(page.selectFirst("main .price-card .price-card__original")?.text().orEmpty(),detail.original)
        assertEquals(page.selectFirst("main .price-card .price-card__save")?.text().orEmpty(),detail.savings)
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendStatus(2,android.os.Bundle().apply {
            putString("stream","Native bundle reading: ${expected.size} named sections, ${expected.sumOf{it.paragraphs.size}} published paragraphs, published price and coupon-entry control observed separately; no code entered or checked.\n")
        })
        val observed=detail.included.mapNotNull { PublicBookRoutes.detail(it.url) }.distinct()
        assertTrue(advertised.isNotEmpty()); assertEquals(advertised,observed)
        val books=PublicBooks.list(PublicBooks.fetch(Site.BOOKS))
        val listed=advertised.filter { target -> books.any { it.url==target } }
        assertTrue(listed.isNotEmpty())
        val sample=listed.first()
        val doc=PublicBooks.fetch(sample)
        val parsed=PublicBooks.detail(sample,doc)
        assertEquals(sample,parsed.url)
        assertEquals(doc.selectFirst("main .book-layout .book-top__title")?.text(),parsed.title)
        println("Public bundle to catalog: advertised="+advertised.size+", listed="+listed.size+", sample offer verified")
    }
}
