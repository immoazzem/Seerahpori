package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class GiftCourseLinkTest {
    private fun models(anchor:String,url:String=Site.GIFT):List<DiscoveryCard> {
        val doc=Jsoup.parse("""<main><section class="gift-hero"><h1 class="courses-hero__title">Gifts</h1>
            <p class="courses-hero__lead">Choose a course</p></section>
            <article class="gift-offer"><div class="gift-offer__body">
            <span class="gift-tag">কোর্স</span><h3 class="gift-offer__title">Course A</h3>
            <div class="gift-offer__foot"><div class="gift-price"><b class="gift-price__now">৳১০</b></div>$anchor</div>
            </div></article></main>""",url)
        return PublicDiscovery.parse(Site.GIFT,doc).cards
    }
    private val link="""<a class="gift-offer__more" href="/courses/sample">বিস্তারিত দেখুন</a>"""
    @Test fun aPublishedDetailsAnchorHasItsOwnMeaningEvenWithoutAGiftCheckout() {
        val plain=models("")
        assertNotEquals("A currently advertised course link must not disappear with the separate gift checkout",plain,models(link))
        assertNull(models(link).single().gift)
    }
}
