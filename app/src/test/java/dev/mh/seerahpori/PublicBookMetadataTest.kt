package dev.mh.seerahpori

import org.junit.Assert.*
import org.junit.Test

class PublicBookMetadataTest {
    private val f=PublicBookMetadataFixture
    @Test fun readerCanFindTheAdvertisedSubtitleWithoutGuessingTheTitle() {
        val cards=PublicBooks.list(f.shelf())
        assertEquals(listOf(f.url),PublicBooks.search(cards,"practice 12").map { it.url })
    }

    @Test fun advertisedSectionsArePairedOrderedVisibleAndScoped() {
        val book=PublicBooks.detail(f.url,f.detail())
        assertEquals(f.subtitle,book.subtitle)
        assertEquals(listOf("about-heading","highlights-heading","author-heading","specs-heading"),book.sections.map { it.id })
        assertEquals(listOf(f.about),book.sections[0].lines)
        assertEquals(listOf("First topic","Second topic"),book.sections[1].lines)
        assertEquals(listOf("Example author","Example public biography."),book.sections[2].lines)
        assertEquals(listOf(BookFact("Edition","Second edition")),book.sections[3].facts)
        assertEquals(listOf("Original heading"),book.contents)
        assertEquals(listOf(f.subtitle,""),PublicBooks.list(f.shelf()).map { it.subtitle })
    }
    @Test fun missingOrAmbiguouslyLabelledSectionDoesNotInventOrSubstituteAnAnswer() {
        val doc=f.detail()
        val body=doc.selectFirst(".book-layout__body")!!
        body.append(f.section("about","Duplicate","<p class=book-section__text>Other summary</p>"))
        body.selectFirst("#highlights-heading")!!.attr("id","mismatch")
        body.selectFirst("#author-heading")!!.parent()!!.attr("hidden","")
        body.selectFirst("dl.book-specs")!!.empty()
        doc.select(".book-top__subtitle").remove()
        val book=PublicBooks.detail(f.url,doc)
        assertEquals("",book.subtitle)
        assertTrue(book.sections.isEmpty())
        assertEquals("৳১০০",book.prices.single().price)
    }
    @Test fun longPublicSummaryIsNotTruncatedAtTheCardLabelLimit() {
        val doc=f.detail()
        val prose="Example sentence. ".repeat(45).trim()
        doc.selectFirst(".book-layout__body #about-heading")!!.parent()!!.selectFirst("p")!!.text(prose)
        assertEquals(prose,PublicBooks.detail(f.url,doc).sections.first().lines.single())
    }
}
