package dev.mh.seerahpori

import org.junit.Assert.*
import org.junit.Test

class PublicBookOfferTermsTest {
    private val f=PublicBookTermsFixture
    private fun parse(body:String=f.digital+f.print+f.free,terms:String="")=
        PublicBooks.detail(PublicBookMetadataFixture.url,f.detail(body,terms))
    @Test fun actualFormatOrderAndAmountsStayIndependent() {
        assertEquals(listOf("Digital edition","Print edition","Free edition"),parse().prices.map { it.label })
        assertEquals(listOf("৳৬০","৳২২০","ফ্রি"),parse().prices.map { it.price })
    }
    @Test fun advertisedTermsAreNotInferredFromPriceOrNeighbours() {
        val p=parse().prices
        assertEquals("Save ৳৪০ (৪০%)",p[0].savings)
        assertEquals("Available on the dashboard after payment.",p[0].accessNote)
        assertEquals("",p[1].savings)
        assertEquals("Delivery quoted separately.",p[1].accessNote)
        assertEquals("",p[2].accessNote)
    }
    @Test fun cardNoticesAreSharedNotAttachedToAnIndividualFormat() {
        val b=PublicBooks.detail(PublicBookMetadataFixture.url,f.detail())
        assertEquals(listOf(BookOfferNotice(listOf("Digital edition","Print edition","Free edition"),
            listOf("Terms are provided by the bookstore."))),b.offerNotices)
        assertTrue(parse().offerNotices.isEmpty())
    }
    @Test fun hiddenCheckoutAndAmbiguousFieldsAreExcluded() {
        val noise="""<form><p class=price-card__save>Private form field</p><p class=enroll__note>Not public</p></form>"""
        val dup="""<p class=price-card__save>First</p><p class=price-card__save>Second</p>"""
        val note="""<p class=enroll__note>Read the published note.<a href='/checkout'>Buy now</a><span inert>Ignore</span></p>"""
        val body=f.offer("Valid","Free",noise+dup,note)+f.digital.replace("class=book-buy","class=book-buy hidden")
        val b=parse(body,"""<ul class=book-trust><li aria-hidden=true>Hidden</li><li><form>Form content</form></li></ul>""")
        assertEquals(listOf(BookPrice("Valid","Free","","","Read the published note.")),b.prices)
        assertTrue(b.offerNotices.isEmpty())
    }
    @Test fun multipleCardsNeverBorrowTheirNeighboursSavingsOrTerms() {
        val d=f.detail(f.digital)
        val side=d.selectFirst("aside.book-layout__side")!!
        side.appendElement("div").addClass("book-price-card").append(f.free)
        side.append("<p class=enroll__note>Ignore this unrelated note</p>")
        val b=PublicBooks.detail(PublicBookMetadataFixture.url,d)
        assertEquals(listOf("Digital edition","Free edition"),b.prices.map { it.label })
        assertEquals(listOf("Digital edition"),b.offerNotices.single().formats)
        assertEquals("",b.prices.last().accessNote)
    }
}
