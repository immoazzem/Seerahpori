package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicCourseDetailsTest {
    private val url=Site.CATALOG+"/quran-shikhi"
    private val bundle=Site.ROOT+"/bundles/pack"
    private val sample=courses.first { it.slug=="quran-shikhi" }.let { it.preview(it.samples.first()) }
    private fun detail(body:String)=Jsoup.parse("<main><h1 class='course-head__title'>Example course</h1>"+body+"</main>")
    @Test fun nativeOutlineShowsPublicTitlesAndOnlyKnownAdvertisedPreviews() {
        val doc=detail("""<header class='course-head'><p class='course-head__desc'>Outline introduction</p></header>
            <a class='course-head__category'>Topic</a>
            <section class='course-block course-points'><h2 class='course-block__title'>Benefits</h2>
            <ul class='course-points__list'><li class='course-points__item'>Practice</li></ul></section>
            <section class='course-block'><ul class='instructors'><li class='instructor'><div class='instructor__body'>
            <h3 class='instructor__name'>Teacher</h3><p class='instructor__designation'>Instructor</p>
            </div></li></ul></section>
            <ul class='curriculum-stats'><li>2 modules</li></ul>
            <details class='curriculum__module'><summary><span class='curriculum__title'>Module 1</span>
            <span class='curriculum__meta'>4 lessons</span></summary><ol class='curriculum__lessons'>
            <li class='curriculum__lesson is-free'><span class='curriculum__lesson-no'>1.1</span><span class='curriculum__lesson-title'>Public preview</span>
            <a class='curriculum__watch' href='$sample'>Play</a></li>
            <li class='curriculum__lesson'><span class='curriculum__lesson-title'>Paid lesson title</span><a class='curriculum__watch' href='$sample'>Ignore</a></li>
            <li class='curriculum__lesson is-free'><span class='curriculum__lesson-title'>Unknown</span><a class='curriculum__watch' href='/courses/quran-shikhi/preview/unverified'>Watch</a></li>
            <li class='curriculum__lesson is-free'><span class='curriculum__lesson-title'>External</span><a class='curriculum__watch' href='https://outside.invalid/example'>Watch</a></li>
            </ol></details><div class='price-card'><span class='price-card__final'>৳৫০০</span><del class='price-card__original'>৳১,৫০০</del></div>""")
        val result=PublicCourseDetails.parse(url,doc)
        assertEquals("Example course",result.title)
        assertEquals("Topic",result.category); assertEquals(listOf("Outline introduction"),result.overview)
        assertEquals(listOf("Practice"),result.points.single().items)
        assertEquals(listOf(PublicInstructor("Teacher","Instructor")),result.instructors)
        assertEquals(listOf("2 modules"),result.stats)
        assertEquals("Module 1",result.modules.single().title)
        assertEquals(listOf(sample,null,null,null),result.modules.single().lessons.map { it.preview })
        assertEquals(listOf(true,false,true,true),result.modules.single().lessons.map { it.free })
        assertEquals("৳৫০০",result.price); assertEquals("৳১,৫০০",result.original)
    }
    @Test fun bundleListsObservedEntriesButNeverOpensUnverifiedOrActionRoutes() {
        val doc=detail("""<a class='bundle-course__link' href='/lp/quran-shikhi'><span class='bundle-course__title'>Included course</span><span class='bundle-course__lessons'>55 lessons</span><span class='bundle-course__price'>৳১,৫০০</span></a>
            <a class='bundle-book' href='/books/sample'><span class='bundle-book__title'>Included book</span><span class='bundle-book__price'>৳১৫০</span></a>
            <a class='bundle-book' href='/books/checkout'><span class='bundle-book__title'>Not a valid destination</span></a>""")
        val result=PublicCourseDetails.parse(bundle,doc)
        assertTrue(result.bundle)
        assertEquals(listOf("Included course","Included book","Not a valid destination"),result.included.map { it.title })
        assertEquals(listOf(null,Site.BOOKS+"/sample",null),result.included.map { it.url })
        assertEquals("",result.price)
    }
    @Test fun courseFaqAndBundleLinkAreReadOnly() {
        val doc=detail("""<div class='faq'><details class='faq__item'><summary class='faq__question'>Question?</summary><p class='faq__answer'>Answer.</p></details></div>
            <div class='price-card'><a class='price-card__bundle' href='/bundles/pack'>Bundle</a><button>Buy</button></div>""")
        val result=PublicCourseDetails.parse(url,doc)
        assertEquals(listOf(PublicFaq("Question?","Answer.")),result.faq)
        assertEquals(bundle,result.relatedBundle)
    }
    @Test fun relatedOffersMustBeExactPublicBundleRoutesFromAnOrdinaryCourse() {
        fun link(href:String)=detail("<div class='price-card'><a class='price-card__bundle' href='"+href+"'>Offer</a></div>")
        assertEquals(bundle,PublicCourseDetails.parse(url,link("/bundles/pack")).relatedBundle)
        for(raw in listOf("/courses/other","/bundles/checkout","/bundles/pack?coupon=1","/lp/quran-shikhi",
                "//other.invalid/bundles/pack","https://outside.invalid/bundles/pack","/bundles/pack/checkout")) {
            assertNull(raw,PublicCourseDetails.parse(url,link(raw)).relatedBundle)
        }
        assertNull(PublicCourseDetails.parse(bundle,link("/bundles/loop")).relatedBundle)
    }
    @Test fun unexpectedPageAndCanonicalMismatchFailClosed() {
        assertThrows(IllegalStateException::class.java) { PublicCourseDetails.parse(url,Jsoup.parse("<main>Login</main>")) }
        assertThrows(IllegalArgumentException::class.java) { PublicCourseDetails.parse(Site.CATALOG+"/payment",detail("")) }
        val mismatch=detail(""); mismatch.head().append("<link rel='canonical' href='https://outside.invalid/detail'>")
        assertThrows(IllegalStateException::class.java) { PublicCourseDetails.parse(url,mismatch) }
    }
    @Test fun helpParsesOfficialFaqAndValidatesDisplayedPhoneLink() {
        val doc=Jsoup.parse("""<main><section class='home-faq'><details class='home-faq__item'><summary class='home-faq__q'>Help?</summary><p class='home-faq__a'>Yes.</p></details></section>
            <section class='contact-cta'><a class='contact-cta__value' href='tel:+8801234567890'>Example phone</a>
            <a class='contact-cta__value' href='javascript:evil()'>Ignore</a><address class='contact-cta__address'>Example office</address></section></main>""")
        val result=PublicHelp.parse(doc)
        assertEquals(listOf(PublicFaq("Help?","Yes.")),result.faq)
        assertEquals("+8801234567890",result.phone)
        assertEquals("Example office",result.address)
        assertThrows(IllegalStateException::class.java) { PublicHelp.parse(Jsoup.parse("<main>Unavailable</main>")) }
    }
}
