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
        val observed=PublicCourseDetails.parse(url,page).included.mapNotNull { PublicBookRoutes.detail(it.url) }.distinct()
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
