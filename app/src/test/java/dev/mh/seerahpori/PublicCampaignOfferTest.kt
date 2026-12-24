package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class PublicCampaignOfferTest {
    private val end=Instant.parse("2026-06-03T18:00:00Z")
    private val start=end.minusSeconds(100)
    private val preview=courses.single { it.slug=="quran-shikhi" }.let { it.preview(it.samples.first()) }
    private val html="""
      <head><link rel="canonical" href="/lp/quran-shikhi"></head>
      <main><section class="lp-hero"><h1 class="lp-hero__title">Published campaign</h1>
      <p class="lp-hero__highlight">Read about this course</p><ul class="lp-hero__badges"><li>Practice</li></ul>
      <div class="lp-hero__actions"><a class="lp-hero__free" href="PREVIEW">Preview</a>
      <a class="lp-buy" href="/courses/wrong/checkout">Pay now</a></div>
      <p class="offer-timer"><time datetime="DEADLINE">cached countdown</time></p></section>
      <section class="lp-ebooks"><ul class="lp-ebooks__grid">
       <li class="lp-ebook"><span class="lp-ebook__title">Book A</span></li>
       <li class="lp-ebook lp-ebook--more"><span class="lp-ebook__title">More</span></li>
       <li class="lp-ebook lp-ebook--extra"><span class="lp-ebook__title">Book B</span></li></ul></section>
      <section id="price" class="lp-price"><div class="price-card lp-price__card">
       <div class="offer-timer offer-timer--card"><time datetime="DEADLINE">rotating clock</time></div>
       <p class="price-card__price"><span class="price-card__final">৳123</span><del class="price-card__original">৳456</del></p>
       <p class="price-card__save">Published savings only</p><div class="enroll__coupon"><button class="coupon__toggle">Have a code?</button>
       <input value="private-code"></div><iframe src="https://example.invalid/secret"></iframe></div></section></main>
    """.trimIndent().replace("PREVIEW",preview.removePrefix(Site.ROOT)).replace("DEADLINE",end.toString())
    private fun read(markup:String=html)=PublicCampaign.parse(Jsoup.parse(markup,PublicCampaign.URL),start)

    @Test fun readsCampaignsOwnFiguresAndBookListNotCheckoutOrFormValues() {
        val p=read()
        assertEquals("Published campaign",p.title); assertEquals("Read about this course",p.introduction)
        assertEquals(listOf("Practice"),p.features); assertEquals(listOf("Book A","Book B"),p.books)
        assertEquals(preview,p.preview); assertTrue(p.couponControl)
        assertEquals(CampaignPrice("৳123","৳456","Published savings only"),p.priceAt(start))
        assertEquals(end,p.deadline); assertEquals(CampaignState.LISTED,p.state(start))
        assertFalse(p.toString().contains("private-code"));assertFalse(p.toString().contains("example.invalid"))
    }
    @Test fun deadlineBoundaryDoesNotLeaveAPreviousOfferVisible() {
        val p=read(); assertNotNull(p.priceAt(end.minusMillis(1)))
        assertEquals(CampaignState.EXPIRED,p.state(end))
        assertNull(p.priceAt(end)); assertNull(p.priceAt(end.plusSeconds(60)))
    }
    @Test fun missingInvalidOrConflictingDeadlineNeverConfirmsTheOffer() {
        for(bad in listOf(html.replace("datetime=","data-none="),html.replace(end.toString(),"next Friday"),
            html.replaceFirst(end.toString(),end.plusSeconds(60).toString()),
            html.replaceFirst("datetime=","data-none="),html.replace("price-card__final","other"))) {
            val p=read(bad); assertEquals(CampaignState.UNVERIFIED,p.state(start)); assertNull(p.priceAt(start))
        }
    }
    @Test fun canonicalAndCoreLayoutChangesDoNotReinterpretOtherPages() {
        for(bad in listOf(html.replace("href=\"/lp/quran-shikhi\"","href=\"/lp/other\""),
            html.replace("lp-hero__title","unknown"),"<main>Sign in</main>")) {
            assertThrows(IllegalArgumentException::class.java) { read(bad) }
        }
    }
    @Test fun unknownMediaOrCheckoutNeverBecomePreviewLinks() {
        for(bad in listOf("/courses/quran-shikhi/checkout", "/courses/quran-shikhi/preview/unknown",preview+"?id=wrong",
            "https://example.invalid/video")) assertNull(read(html.replace(preview.removePrefix(Site.ROOT),bad)).preview)
    }
    @Test fun observedTimeAdvancesIfDeviceWallClockFallsBehind() {
        val info=read().copy(observedTick=1000L)
        assertEquals(start.plusSeconds(3),info.currentTime(start.minusSeconds(300),3_000_001_000L))
        assertEquals(end,info.currentTime(end,2000))
    }
}
