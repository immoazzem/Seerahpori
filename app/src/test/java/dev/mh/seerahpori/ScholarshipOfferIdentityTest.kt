package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class ScholarshipOfferIdentityTest {
    private fun card(link:String):DiscoveryCard {
        val doc=Jsoup.parse("""<main><section class="sch-hero"><h1 class="sch-hero__title">Scholarships</h1><p class="sch-hero__lead">Choose</p><a class="sch-tabs__tab is-active" href="/scholarship">Give</a></section><section class="sch-products"><ul><li class="sch-card"><h3 class="gift-card__title">Sample course</h3><p class="sch-share">One share</p><p class="sch-card__price"><span class="sch-price-label">একজনের স্কলারশিপ</span><span>৳১৭</span></p>$link</li></ul></section></main>""", Site.SCHOLARSHIP)
        return PublicDiscovery.parse(Site.SCHOLARSHIP,doc).cards.single()
    }
    private fun anchor(dest:String) = """<a class="sch-card__cta" href="$dest">স্কলারশিপ দিন</a>"""
    @Test fun aPublicGiveCardKeepsItsOwnCalculatorDistinctFromAnOfferWithoutOne() {
        assertNotEquals("Clickable scholarship estimate must be bound to its advertised offer",
            card(""),card(anchor("/scholarship/give/course/sample")))
    }
    @Test fun aCourseCampaignIsNotTheLegacyBudgetCalculatorEvenWhenTitleAndRateMatch() {
        val old="/scholarship/give/course/sample"
        val current="/scholarship/course/sample"
        val oldOffer=checkNotNull(card(anchor(old)).planner)
        assertEquals(17L,oldOffer.unit)
        assertEquals("Sample course",oldOffer.title)
        assertEquals(Site.ROOT+old,oldOffer.url)
        assertNull(card(anchor(current)).planner)
        assertNull(card(anchor(Site.ROOT+current)).planner)
        var catalogReads=0;var detailReads=0
        val candidate=oldOffer.copy(url=Site.ROOT+current)
        assertThrows(IllegalArgumentException::class.java) {
            ScholarshipEstimator.load(candidate,{ catalogReads++;error("Unexpected catalog read") },
                { detailReads++;error("Unexpected detail read") })
        }
        assertEquals(0,catalogReads);assertEquals(0,detailReads)
    }
    @Test fun checkoutForeignQueryAndAmbiguousLinksDoNotMakeACardActionable() {
        val base=card("")
        listOf("/scholarship/apply/course/sample","/scholarship/give/course/sample?count=5",
            "//example.org/scholarship/give/course/sample","/scholarship/give/course/../sample").forEach {
            assertEquals(base,card(anchor(it)))
        }
        assertEquals(base,card(anchor("/scholarship/give/course/sample")+anchor("/scholarship/give/course/another")))
    }
}
