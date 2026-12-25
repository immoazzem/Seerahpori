package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicBundleCouponNoticeTest {
    private val bundle=PublicCampaign.BUNDLE
    private val button="""<button type="button" class="coupon__toggle coupon--compact"><svg aria-hidden="true" viewBox="0 0 10 10"><path d="M0 0h8v8z"/></svg>কুপন কোড আছে?</button>"""
    private fun holder(contents:String) = """<div class="enroll"><div class="enroll__coupon">$contents</div></div>"""
    private fun card(contents:String) = """<aside class="course-aside"><div class="price-card">
        <b class="price-card__final">৳৫০০</b><del class="price-card__original">৳৪,৫০০</del>
        <p class="price-card__save">প্রকাশিত সাশ্রয়</p>$contents</div></aside>"""
    private fun data(markup:String,url:String=bundle) = PublicCourseDetails.parse(url,Jsoup.parse(
        """<main><h1 class="course-head__title">Public example</h1>$markup</main>"""))

    @Test fun noticeDescribesEntryOnlyAndPricesRemainTheProvidersOwn() {
        val yes=data(card(holder(button)))
        val no=data(card(holder("")))
        assertTrue(yes.hasPublishedCouponEntry); assertFalse(no.hasPublishedCouponEntry)
        assertTrue(data(card(holder(button.replace(Regex("<svg.*?</svg>"),"")))).hasPublishedCouponEntry)
        assertEquals(no.copy(hasPublishedCouponEntry=true),yes)
        assertEquals("৳৫০০",yes.price); assertEquals("৳৪,৫০০",yes.original); assertEquals("প্রকাশিত সাশ্রয়",yes.savings)
    }

    @Test fun ignoresDecoysWrongRoutesCheckoutsAndAmbiguity() {
        val row=holder(button)
        for(markup in listOf(
            row+card(""), card("")+"<footer>$row</footer>",
            card("<aside>$row</aside>"),card("<form>$row</form>"),card(holder(button+button)),
            card(row)+card(row),card(holder(button.replace("button\" class","submit\" class"))),
            card(holder("""<a class="coupon__toggle" href="/checkout">কুপন কোড আছে?</a>""")),
            card(holder("<input name='coupon'>")),card(holder(button.replace("কুপন কোড আছে?","Not available"))))) {
            assertFalse(markup,data(markup).hasPublishedCouponEntry)
        }
        assertFalse(data(card(row),Site.CATALOG+"/ordinary").hasPublishedCouponEntry)
    }

    @Test fun disabledHiddenInertAndChangedCopyNeverPresentAnOffer() {
        for(attr in listOf("disabled","hidden","inert","aria-hidden='true'","aria-disabled='true'",
                "style='display: none'","style='visibility: hidden'")) {
            assertFalse(attr,data(card(holder(button.replace("<button ","<button $attr ")))).hasPublishedCouponEntry)
        }
        assertFalse(data("<section hidden>"+card(holder(button))+"</section>").hasPublishedCouponEntry)
        assertFalse(data(card(holder(button.replace("কুপন কোড আছে?","<span hidden>কুপন কোড আছে?</span>")))).hasPublishedCouponEntry)
    }
}
