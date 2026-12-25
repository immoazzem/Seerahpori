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
        var primaryPreviews=0
        var courseCouponCount=0; var sampleCoupon=false
        var paragraphCount=0; var instructorCount=0; var bioCount=0
        for(course in ordinary) {
            val doc=PublicCourseDetails.fetch(course.url)
            // Compare every public metadata field with its own page/card; do not open a lesson or carry cookies.
            val paragraphs=doc.select("main .course-main > header.course-head > p.course-head__desc")
                .map {it.text()}.filter(String::isNotBlank)
            val faculty=doc.select("main .course-main > section.course-block > .instructors > li.instructor").mapNotNull { card ->
                val name=card.selectFirst(".instructor__body > .instructor__name")?.text().orEmpty()
                if(name.isBlank()) null else PublicInstructor(name,
                    card.selectFirst(".instructor__body > .instructor__designation")?.text().orEmpty(),
                    card.select(".instructor__body > .instructor__bio").map{it.text()}.filter(String::isNotBlank))
            }
            val details=PublicCourseDetails.parse(course.url,doc)
            assertEquals(course.url,details.url); assertEquals(paragraphs,details.overview); assertEquals(faculty,details.instructors)
            // Independent boundary: the same anonymous page advertises both the shortcut and a
            // free curriculum link to a sample of this course. Do not request the lesson here.
            val top=doc.select("main .course-main > .enrolled-count > a.enrolled-count__free[href]")
            val actions=doc.select("main aside.course-aside > .price-card > a.free-demo[href]")
            val advertisedPreview=if(top.size<=1 && actions.size<=1) (top+actions).map { it.absUrl("href") }.distinct().singleOrNull() else null
            val expected=advertisedPreview?.takeIf { link -> Student.preview(link)?.url==course.url &&
                doc.select("main .course-main details.curriculum__module li.curriculum__lesson.is-free a.curriculum__watch[href]")
                    .count { it.absUrl("href")==link }==1 }
            assertEquals("Primary preview differs from this course's advertised, supported free lesson",expected,details.primaryFreePreview)
            if(expected!=null) primaryPreviews++
            // Anonymous public price-card metadata only; never read fields or operate the widget.
            val priceCard=doc.select("main aside.course-aside > .price-card").singleOrNull()
            val toggle=priceCard?.select(".enroll__coupon > button[type=button].coupon__toggle")
                ?.singleOrNull {it.ownText()=="কুপন কোড আছে?"}
            val rendered=toggle!=null && (listOf(toggle)+toggle.parents()).none {
                it.hasAttr("hidden") || it.hasAttr("inert") || it.hasAttr("disabled") ||
                    it.attr("aria-hidden").equals("true",true) || it.attr("aria-disabled").equals("true",true)
            }
            assertEquals("Ordinary course coupon availability must match its own price card",rendered,details.hasPublishedCouponEntry)
            assertEquals(priceCard?.selectFirst(".price-card__final")?.text().orEmpty(),details.price)
            assertEquals(priceCard?.selectFirst(".price-card__original")?.text().orEmpty(),details.original)
            assertEquals(priceCard?.selectFirst(".price-card__save")?.text().orEmpty(),details.savings)
            if(rendered) { courseCouponCount++; if(course.url==Site.CATALOG+"/ummul-muminin-11") sampleCoupon=true }
            paragraphCount+=paragraphs.size; instructorCount+=faculty.size; bioCount+=faculty.sumOf{it.biography.size}
            val raw=doc.selectFirst("main .price-card a.price-card__bundle[href]")?.attr("href")
            val advertised=PublicCourseRoutes.detail(raw)?.takeIf{it.startsWith(Site.ROOT+"/bundles/")}
            assertEquals(advertised,details.relatedBundle)
            if(advertised==null) continue
            advertisedCount++
            if(advertised !in bundles || !seen.add(advertised)) continue
            val destination=PublicCourseDetails.fetch(advertised)
            val parsed=PublicCourseDetails.parse(advertised,destination)
            assertEquals(advertised,parsed.url); assertTrue(parsed.bundle)
            assertEquals(destination.selectFirst("main .course-head__title")?.text(),parsed.title)
        }
        assertTrue("Expected published entry on the tracked ordinary course",sampleCoupon)
        println("Ordinary course price cards compared: "+ordinary.size+", visible coupon entry on "+courseCouponCount+"; no code entered.")
        assertTrue("No published overview paragraphs across the course catalog",paragraphCount>0)
        assertTrue("No named instructors with published biographies",instructorCount>0 && bioCount>0)
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendStatus(2,android.os.Bundle().apply {
            putString("stream","Primary free preview: $primaryPreviews / ${ordinary.size} ordinary courses. Course reading: ${ordinary.size} ordinary courses, $paragraphCount overview paragraphs, $instructorCount instructor cards and $bioCount biographies verified.\n")
        })
        assertTrue("No current catalogued course-to-bundle target",seen.isNotEmpty())
        println("Public course→bundle: "+ordinary.size+" ordinary courses, "+advertisedCount+" advertised, "+seen.size+" distinct listed targets verified")
    }
}
