package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class ScholarshipEstimatorTest {
    private val offer=ScholarshipOffer(Site.ROOT+"/scholarship/give/course/sample","Sample study",17)
    private fun form()=Jsoup.parse("""
    <main><a class="checkout__back" href="/scholarship">Back</a>
    <section class="checkout-card" aria-labelledby="sch-give-form"><form><h2 id="sch-give-form">কতজনকে দেবেন?</h2>
    <div class="sch-mode" role="tablist"><button type="button" class="sch-mode__tab" role="tab" aria-selected="true">জন হিসেবে</button>
    <button type="button" class="sch-mode__tab" role="tab" aria-selected="false">টাকা হিসেবে</button></div>
    <div class="sch-choices"><button type="button" class="sch-choice" aria-pressed="false">৫ জন</button>
    <button type="button" class="sch-choice" aria-pressed="true">১০ জন</button>
    <button type="button" class="sch-choice" aria-pressed="false">২০ জন</button>
    <button type="button" class="sch-choice" aria-pressed="false">অন্য সংখ্যা</button></div>
    <input name="display_name" value="Synthetic secret"><input type="hidden" name="csrf" value="Synthetic secret">
    <button type="submit">Synthetic payment action</button></form></section>
    <aside class="checkout-card checkout-summary" aria-labelledby="sch-give-summary"><h2 id="sch-give-summary">Summary</h2>
    <p class="checkout-summary__name"><span class="gift-kind">কোর্স</span>Sample study<span class="sch-summary__price">৳৯９９</span></p>
    <dl class="checkout-summary__rows"><div><dt>একজনের স্কলারশিপ<span class="sch-summary__parts">An unrelated display</span></dt><dd>৳১৭</dd></div>
    <div><dt>জন</dt><dd>× <!-- -->১০</dd></div><div class="checkout-summary__total"><dt>মোট</dt><dd>৳১৭০</dd></div></dl></aside>
    </main>""",offer.url)

    @Test fun sourceControlsAndDefaultMustAgreeWithTheSelectedOfferAndSummary() {
        val d=form()
        val p=ScholarshipEstimator.parse(offer,d)
        assertEquals(listOf(5,10,20),p.presets);assertEquals(10,p.initial)
        assertEquals(17L,p.offer.unit)
        assertFalse(p.toString().contains("Synthetic"))
        d.select(".sch-choice[aria-pressed=true]").single().attr("aria-pressed","false")
        val five=d.select(".sch-choice").first()!!.attr("aria-pressed","true")
        assertTrue(runCatching{ScholarshipEstimator.parse(offer,d)}.isFailure)
        d.select("dl dd")[1].text("× ৫"); d.select("dl dd")[2].text("৳৮৫")
        assertEquals(5,ScholarshipEstimator.parse(offer,d).initial)
        five.attr("hidden","");assertTrue(runCatching{ScholarshipEstimator.parse(offer,d)}.isFailure)
    }
    @Test fun priceWrongProductInvalidSummaryAndChangedModeAreNotSubstituted() {
        val cases=listOf<(org.jsoup.nodes.Document)->Unit>(
            { it.select(".checkout-summary__name").single().text("Other") },
            { it.select("dl dd")[0].text("৳৯৯৯") },
            { it.select("dl dd")[2].text("৳১৭১") },
            { it.select("dl dd")[2].text("৳১৭,০") },
            { it.select(".sch-mode__tab").last()!!.text("Another option") },
            { it.select(".sch-choice")[1].after(it.select(".sch-choice")[1].outerHtml()) },
            { it.select("aside").single().attr("aria-hidden","true") },
            { it.select(".checkout__back").single().attr("href","/gift") }
        )
        for(change in cases) {val d=form(); change(d); assertTrue(runCatching { ScholarshipEstimator.parse(offer,d) }.isFailure)}
    }
    @Test fun withdrawalDuplicateAndChangedPriceOrTitlePreventDetailNetworkRead() {
        fun listing(vararg refs:ScholarshipOffer)=DiscoveryInfo(Site.SCHOLARSHIP,"Give","",refs.map { DiscoveryCard(it.title,"",planner=it) },emptyList())
        for(source in listOf(listing(),listing(offer,offer),listing(offer.copy(unit=18)),listing(offer.copy(title="Changed")),listing(offer).copy(route=Site.GIFT))) {
            var fetched=false
            assertTrue(runCatching { ScholarshipEstimator.load(offer,{source}) { fetched=true;form() } }.isFailure)
            assertFalse(fetched)
        }
        val seen=mutableListOf<String>()
        assertEquals(10,ScholarshipEstimator.load(offer,{listing(offer)}) { seen+=it;form() }.initial)
        assertEquals(listOf(offer.url),seen)
    }
    @Test fun correctlyShapedDetailsAtAnotherUrlCannotServeTheChosenCourse() {
        val other=Jsoup.parse(form().outerHtml(),Site.ROOT+"/scholarship/give/course/other")
        assertTrue(runCatching {ScholarshipEstimator.parse(offer,other)}.isFailure)
    }
    @Test fun amountRoundsDownAndStopsAtTheObservedFiveHundredLearnerCap() {
        assertEquals(ScholarshipQuote(2,34,5),ScholarshipEstimator.quote(17,true,"৩৯"))
        assertEquals(ScholarshipQuote(0,0,16),ScholarshipEstimator.quote(17,true,"16"))
        assertEquals(ScholarshipQuote(500,8500,17),ScholarshipEstimator.quote(17,true,"8517"))
        assertEquals(ScholarshipQuote(3,51,0),ScholarshipEstimator.quote(17,false,"৩"))
        assertEquals(ScholarshipQuote(500,8500,0),ScholarshipEstimator.quote(17,false,"500"))
        for(value in listOf("","0","501","-1","2.9","2,5","1e3","99999999999999999999999")) {
            assertNull(value,ScholarshipEstimator.quote(17,false,value))
        }
        assertNull(ScholarshipEstimator.quote(Long.MAX_VALUE,false,"2"))
        assertNull(ScholarshipEstimator.quote(0,true,"250"))
        assertNull(ScholarshipEstimator.quote(17,true,"9007199254740992"))
    }
}
