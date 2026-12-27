package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicGiftChoiceTest {
    private val target="/gift/checkout?offer=00000000-0000-4000-8000-000000000001"
    private fun card(cta:String,details:String="/courses/sample")=Jsoup.parse("""
        <main><section class="gift-hero"><h1 class="courses-hero__title">Gifts</h1>
        <p class="courses-hero__lead">Pick a gift</p></section><article class="gift-offer"><div class="gift-offer__body">
        <span class="gift-tag">কোর্স</span><h3 class="gift-offer__title">Synthetic course</h3>
        <div class="gift-offer__foot"><div class="gift-price"><span class="gift-price__now">৳৫০</span><del class="gift-price__was">৳৭০</del></div>
        <a class="gift-offer__more" href="$details">বিস্তারিত দেখুন</a></div>$cta</div></article></main>""", Site.GIFT)
    private fun action(url:String)="""<a class="btn gift-offer__cta" href="$url">এখনই উপহার দিন</a>"""
    private fun parsed(cta:String,details:String="/courses/sample")=PublicDiscovery.parse(Site.GIFT,card(cta,details)).cards.single()
    @Test fun verifiedPublicGiftIsSelectableButListingKeepsNoCheckoutIdentifier() {
        val listed=parsed(action(target))
        assertNotEquals("A published gift-specific preview should not be lost at the list boundary",parsed(""),listed)
        assertFalse(listed.toString().contains("00000000-"))
    }
    @Test fun noPreviewForMissingProductOrAmbiguousOrUnrelatedCheckout() {
        val unavailable=parsed("")
        for(url in listOf("/checkout?offer=x",target+"&count=2","//foreign.invalid"+target, target+"#more")) {
            assertEquals(unavailable,parsed(action(url)))
        }
        assertEquals(unavailable,parsed(action(target)+action(target)))
        // A non-course link loses both independent actions, not only the recipient preview.
        assertEquals(unavailable.copy(giftCourse=null),parsed(action(target),"/books/sample"))
    }
}
