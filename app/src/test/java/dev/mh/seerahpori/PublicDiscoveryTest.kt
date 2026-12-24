package dev.mh.seerahpori
import org.jsoup.Jsoup
import org.junit.Test
import org.junit.Assert.*

class PublicDiscoveryTest {
    private fun document(content:String)=Jsoup.parse("<main>"+content+"</main>")
    @Test fun emptyWorkshopIsExplicitNotAnUnparsedListing() {
        val fixture=document("""
        <section class="courses-hero"><h1 class="courses-hero__title">Workshops</h1><p class="courses-hero__lead">Example lead</p></section>
        <section class="courses"><div class="courses-empty"><p class="courses-empty__title">None listed</p><p class="courses-empty__hint">Check later</p></div></section>""")
        val result=PublicDiscovery.parse(Site.WORKSHOPS,fixture)
        assertEquals(emptyList<DiscoveryCard>(),result.cards)
        assertEquals(listOf("None listed","Check later"),result.notices)
        fixture.selectFirst(".courses")!!.append("<article>Unexpected populated catalog</article>")
        assertTrue(runCatching { PublicDiscovery.parse(Site.WORKSHOPS,fixture) }.isFailure)
        fixture.selectFirst(".courses-empty")!!.remove()
        assertTrue(runCatching { PublicDiscovery.parse(Site.WORKSHOPS,fixture) }.isFailure)
    }
    @Test fun giftShowsPublishedPriceWithoutCheckoutOrRecipientData() {
        val fixture=document("""
        <section class="gift-hero"><h1 class="courses-hero__title">Give a gift</h1><p class="courses-hero__lead">Example lead</p></section>
        <article class="gift-offer"><h3 class="gift-offer__title">Sample course</h3><p class="gift-offer__summary">Summary</p>
        <span class="gift-price__now">100</span><del class="gift-price__was">200</del>
        <a class="gift-offer__cta" href="/gift/checkout?offer=secret">Buy</a><input name="recipient" value="private"></article>""")
        val result=PublicDiscovery.parse(Site.GIFT,fixture)
        assertEquals("100",result.cards.single().price)
        assertEquals("200",result.cards.single().previousPrice)
        assertFalse(result.toString().contains("secret"))
        assertFalse(result.toString().contains("private"))
        fixture.selectFirst(".gift-offer__summary")!!.remove()
        assertEquals("",PublicDiscovery.parse(Site.GIFT,fixture).cards.single().summary)
    }
    @Test fun scholarshipTabMustMatchObservedActiveLink() {
        val text="""
        <section class="sch-hero"><h1 class="sch-hero__title">Scholarships</h1><p class="sch-hero__lead">Example lead</p>
        <a class="sch-tabs__tab is-active" href="/scholarship?tab=apply">Receive</a></section>
        <section class="sch-products"><li class="sch-card"><h3 class="gift-card__title">Course</h3>
        <p class="sch-seats">Example seats</p><p class="sch-card__price">Free</p></li></section>"""
        val result=PublicDiscovery.parse(Site.SCHOLARSHIP_APPLY,document(text))
        assertEquals("Example seats",result.cards.single().summary)
        assertTrue(runCatching { PublicDiscovery.parse(Site.SCHOLARSHIP,document(text)) }.isFailure)
        assertFalse(PublicDiscovery.allowed(Site.SCHOLARSHIP_APPLY+"&token=bad"))
    }
    @Test fun scholarshipGivePreservesPublishedShareAndPrice() {
        val fixture=document("""
        <section class="sch-hero"><h1 class="sch-hero__title">Scholarships</h1><p class="sch-hero__lead">Example lead</p>
        <a class="sch-tabs__tab is-active" href="/scholarship">Give</a></section>
        <section class="sch-products"><li class="sch-card"><h3 class="gift-card__title">Course</h3>
        <p class="sch-share">One share</p><p class="sch-card__price">100</p></li></section>""")
        val result=PublicDiscovery.parse(Site.SCHOLARSHIP,fixture)
        assertEquals("One share",result.cards.single().summary)
        assertEquals("100",result.cards.single().price)
    }
}