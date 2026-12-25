package dev.mh.seerahpori

import org.junit.Assert.*
import org.junit.Test

class PublicRelatedBooksTest {
    private val f=PublicRelatedFixture
    @Test fun nativeDetailShowsOnlyCurrentVisibleDistinctOfficialProductsInDisplayOrder() {
        val rows=listOf(f.card(f.next,"Second",f.price),f.card(f.source,"Self"),f.card(f.next,"Duplicate"),
            f.card("/books/third","Third"),f.card("/books/checkout","checkout"),f.card("/books/second?format=ebook","format"),
            f.card("/books/second/read","reader"),f.card("https://example.com/books/not-ours","external"),
            f.card("/books/untitled","<span hidden>hidden</span>"),f.card("/books/secret","Not displayed").replace("<li ","<li hidden "))
        val result=PublicBooks.detail(f.source,f.sourceDetail(rows.joinToString(""))).related!!
        assertEquals(f.heading,result.heading)
        assertEquals(listOf(PublicRelatedBook(f.next,"Second","Second author","৳৫০","৳১২০","৫৮% ছাড়"),
            PublicRelatedBook(Site.BOOKS+"/third","Third","","","","")),result.books)
    }
    @Test fun absentHiddenAmbiguousOrOutsideShelfNeverBorrowsProductLinks() {
        val docs=listOf(PublicBookMetadataFixture.detail(),
            f.sourceDetail().apply {selectFirst("section.more-books")!!.attr("aria-hidden","true")},
            f.sourceDetail().apply {selectFirst("h2.more-books__title")!!.attr("id","wrong-id")},
            f.sourceDetail().apply {selectFirst("main")!!.append(f.shelf(f.card(f.next,"Duplicate section")))},
            PublicBookMetadataFixture.detail().apply {selectFirst(".book-layout__side")!!.append(f.shelf(f.card(f.next,"Outside")))},
            f.sourceDetail().apply {selectFirst("ul.more-books__shelf")!!.empty()})
        docs.forEach { assertNull(PublicBooks.detail(f.source,it).related) }
    }
    @Test fun privateOrAmbiguousFieldsAreNotPromotedIntoVisibleCardContent() {
        val doc=f.sourceDetail(f.card(f.next,"Second",f.price))
        doc.selectFirst(".more-books__author")!!.attr("hidden","")
        doc.selectFirst(".more-books__price")!!.attr("aria-hidden","true")
        doc.selectFirst(".more-books__stand")!!.append("""<span class="more-books__off">Surprise</span>""")
        val only=PublicBooks.detail(f.source,doc).related!!.books.single()
        assertEquals(PublicRelatedBook(f.next,"Second","","","",""),only)
    }
}
