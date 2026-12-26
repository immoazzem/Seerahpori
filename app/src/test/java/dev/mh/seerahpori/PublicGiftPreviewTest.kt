package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.Assert.*
import org.junit.Test

class PublicGiftPreviewTest {
    private val target="/gift/checkout?offer=00000000-0000-4000-8000-000000000001"
    private val second="/gift/checkout?offer=00000000-0000-4000-8000-000000000002"
    private val choice=PublicGiftChoice("sample","Synthetic course","৳৫০","৳৭০")
    private fun row(slug:String="sample",dst:String=target,title:String="Synthetic course",price:String="৳৫০")="""
        <article class="gift-offer"><div class="gift-offer__body"><span class="gift-tag">কোর্স</span>
        <h3 class="gift-offer__title">$title</h3><div class="gift-offer__foot">
        <span class="gift-price__now">$price</span><del class="gift-price__was">৳৭০</del>
        <a class="gift-offer__more" href="/courses/$slug">বিস্তারিত দেখুন</a></div>
        <a class="gift-offer__cta" href="$dst">এখনই উপহার দিন</a></div></article>"""
    private fun shelf(rows:String,where:String=Site.GIFT)=Jsoup.parse("<main>$rows</main>",where)
    private fun detail(url:String=Site.ROOT+target)=Jsoup.parse("""
        <main><a class="checkout__back" href="/gift">Back</a><form>
        <input type="hidden" value="do-not-use"><input name="email" value="do-not-use">
        <div class="checkout-field"><label for="gift-note">শুভেচ্ছা বার্তা (ঐচ্ছিক)</label>
        <textarea id="gift-note" name="note" maxlength="300"></textarea><p class="checkout-field__hint">০/৩০০</p></div>
        <button type="submit">Not part of the preview</button></form>
        <aside class="gift-preview"><div class="gift-preview__card">
        <p class="gift-preview__to">আসসালামু আলাইকুম,</p><p class="gift-preview__from">আপনার জন্য একটি উপহার</p>
        <p class="gift-preview__note is-empty">আপনার শুভেচ্ছা বার্তা এখানে দেখা যাবে।</p>
        <div class="gift-preview__product"><span class="gift-preview__info"><small>কোর্স</small><strong>Synthetic course</strong></span></div>
        <dl class="gift-preview__price"><dt>উপহার মূল্য</dt><dd><del>৳<!-- -->৭০</del>৳<!-- -->৫০</dd></dl>
        </div></aside></main>""",url)
    @Test fun independentSourceAndCardAgreeEvenWhenReactSplitsCurrencyTextNodes() {
        val reads=mutableListOf<String>()
        val p=PublicGiftCards.load(choice,{shelf(row())}) { url -> reads+=url;detail(url) }
        assertEquals(listOf(Site.ROOT+target),reads)
        assertEquals(choice,p.choice);assertEquals(300,p.limit)
        assertFalse(p.toString().contains("00000000"));assertFalse(p.toString().contains("do-not-use"))
    }
    @Test fun noDetailReadForWithdrawnChangedOrAmbiguouslyAdvertisedOffer() {
        for(listing in listOf(shelf(""),shelf(row(price="৳৫১")),shelf(row(title="Different course")),
            shelf(row()+row(dst=second)),shelf(row()+row("other",target,"Other")),
            shelf(row().replace("class=\"gift-offer__cta\"","class=\"gift-offer__cta\" aria-hidden=\"true\"")),
            shelf(row(),Site.WORKSHOPS))) {
            var detailRead=false
            assertTrue(runCatching {PublicGiftCards.load(choice,{listing}){detailRead=true;detail(it)}}.isFailure)
            assertFalse(detailRead)
        }
    }
    @Test fun differentResponseIdentityPriceOrUnexpectedOrPersonalizedCardIsNotPreviewed() {
        val edits=listOf<(Document)->Unit>(
            {it.select("strong").single().text("A different gift")},{it.select("dd").single().text("৳৫৫")},
            {it.select("del").single().text("৳৭৫")},{it.select("small").single().text("A book")},
            {it.select(".gift-preview__to").single().text("Personalized")},{it.select(".gift-preview__from").single().text("Personalized")},
            {it.select("textarea").attr("disabled","")},{it.select("textarea").single().text("prior note")},
            {it.select("textarea").attr("maxlength","9000")},{it.select("textarea").attr("id","other")},
            {it.select(".gift-preview__note").removeClass("is-empty")},{it.select("aside").attr("hidden","")},
            {it.select(".checkout__back").attr("href","/dashboard")},
            {it.select(".checkout-field__hint").single().text("১৫/৩০০")})
        for(edit in edits) {
            val doc=detail();edit(doc)
            assertTrue(runCatching{PublicGiftCards.load(choice,{shelf(row())}){doc}}.isFailure)
        }
        assertTrue(runCatching {PublicGiftCards.load(choice,{shelf(row())}) { detail(Site.ROOT+second) }}.isFailure)
    }
    @Test fun insertingAtTheLimitNeverDeletesTheUneditedEndOfTheGreeting() {
        assertEquals("abcd",PublicGiftCards.limit("abXcd",4,"abcd"))
        assertEquals("abXcd",PublicGiftCards.limit("abXYZcd",5,"abcd"))
        assertEquals("ab📚cd",PublicGiftCards.limit("ab📚Xcd",6,"abcd"))
        assertEquals("abcd",PublicGiftCards.limit("ab📚cd",5,"abcd"))
    }
    @Test fun maximumUsesUtf16UnitsAndDoesNotLeaveHalfOfAnAstralCharacter() {
        assertEquals("শুভ 📚",PublicGiftCards.limit("শুভ 📚",7))
        assertEquals("abc",PublicGiftCards.limit("abc📚z",4))
        assertEquals("ab📚",PublicGiftCards.limit("ab📚z",4))
        assertEquals("a\nb",PublicGiftCards.limit("a\r\nb",5))
        assertEquals("",PublicGiftCards.limit("",300))
    }
}
