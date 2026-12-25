package dev.mh.seerahpori

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Anonymous HTML metadata only. Read advertised course/catalog links independently; no hard-coded offers. */
@RunWith(AndroidJUnit4::class)
class PublicRelatedBundleLiveDeviceTest {
    @Test fun advertisedLinksLeadToMatchingPublishedBundleDetails() {
        val index=PublicCourseCategories.load(Site.CATALOG)
        val bundles=index.items.filter {it.bundle}.map {it.url}.toSet()
        val ordinary=index.items.filterNot {it.bundle}
        assertTrue(ordinary.isNotEmpty())
        val seen=mutableSetOf<String>()
        var advertisedCount=0
        for(course in ordinary) {
            val doc=PublicCourseDetails.fetch(course.url)
            val raw=doc.selectFirst("main .price-card a.price-card__bundle[href]")?.attr("href")
            val advertised=PublicCourseRoutes.detail(raw)?.takeIf{it.startsWith(Site.ROOT+"/bundles/")}
            assertEquals(advertised,PublicCourseDetails.parse(course.url,doc).relatedBundle)
            if(advertised==null) continue
            advertisedCount++
            if(advertised !in bundles || !seen.add(advertised)) continue
            val destination=PublicCourseDetails.fetch(advertised)
            val parsed=PublicCourseDetails.parse(advertised,destination)
            assertEquals(advertised,parsed.url); assertTrue(parsed.bundle)
            assertEquals(destination.selectFirst("main .course-head__title")?.text(),parsed.title)
        }
        assertTrue("No current catalogued course-to-bundle target",seen.isNotEmpty())
        println("Public course→bundle: "+ordinary.size+" ordinary courses, "+advertisedCount+" advertised, "+seen.size+" distinct listed targets verified")
    }
}
