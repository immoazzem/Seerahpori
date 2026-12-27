package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicBooksTest {
    private fun card(link:String,title:String,price:String="৳১২০",author:String="Example author")="""
        <article class="book-card"><a class="book-card__link" href="$link">
        <span class="book-card__cover"><span class="book-card__off">৪০% ছাড়</span></span>
        <span class="book-card__body"><span class="book-card__formats"><span class="book-format">ই-বুক</span></span>
        <h2 class="book-card__title">$title</h2><span class="book-card__author">$author</span>
        <span class="book-card__final">$price</span><del class="book-card__original">৳২০০</del>
        </span></a></article>"""
    private fun shelf(vararg cards:String)=Jsoup.parse("<main>"+cards.joinToString("")+"</main>")
    private val paid=PublicBookRoutes.detail("/books/example-paid")!!
    private val free=PublicBookRoutes.detail("/books/example-free")!!

    @Test fun acceptsOnlyCleanFirstPartyPublicBookDetails() {
        assertEquals(Site.ROOT+"/books/example-paid",paid)
        assertEquals(paid,PublicBookRoutes.detail("https://seerahpori.com/books/example-paid"))
        listOf("/books","/books/","/books/checkout","/books/claim","/books/example/checkout",
            "/dashboard/books/example","//www.seerahpori.com/books/example","https://outside.invalid/books/example",
            "http://www.seerahpori.com/books/example","https://www.seerahpori.com:443/books/example",
            "https://user@www.seerahpori.com/books/example","/books/example?buy=1","/books/example#read",
            "/books/%2e%2e","/books/example%2fcheckout","/books/ example","/books/../books/example"
        ).forEach { assertNull(it,PublicBookRoutes.detail(it)) }
        assertTrue(PublicBookRoutes.allowed(Site.BOOKS))
        assertTrue(PublicBookRoutes.allowed(paid))
        assertFalse(PublicBookRoutes.allowed("/books/example-paid"))
        assertFalse(PublicBookRoutes.allowed("https://seerahpori.com/books/example-paid"))
    }

    @Test fun listUsesOnlyPublicCardsAndKeepsFreeAndPaidOfferMetadata() {
        val first=card("/books/example-paid","Sample ১০০ words")
        val second=card("/books/example-free","Free title","ফ্রি","Another writer")
        val result=PublicBooks.list(shelf(first,second,first,card("https://outside.invalid/books/other","Bad"),
            card("/books/claim","Not a book"),card("/books/empty","")))
        assertEquals(listOf(paid,free),result.map { it.url })
        assertEquals("Sample ১০০ words",result.first().title)
        assertEquals("Example author",result.first().author)
        assertEquals(listOf("ই-বুক"),result.first().formats)
        assertEquals("৳১২০",result.first().price)
        assertEquals("৳২০০",result.first().original)
        assertEquals("ফ্রি",result.last().price)
    }

    @Test fun resultsFilterByTitleAuthorAndBengaliDigits() {
        val result=PublicBooks.list(shelf(card("/books/example-paid","Sample ১০০ words"),card("/books/example-free","Second","ফ্রি","Another writer")))
        assertEquals(listOf(paid),PublicBooks.search(result,"100").map {it.url})
        assertEquals(listOf(free),PublicBooks.search(result," WRITER ").map {it.url})
        assertEquals(result,PublicBooks.search(result," "))
        assertTrue(PublicBooks.search(result,"unknown").isEmpty())
    }

    @Test fun listDoesNotReportLoginOrUnknownMarkupAsEmptyShelf() {
        assertThrows(IllegalStateException::class.java) { PublicBooks.list(Jsoup.parse("<main>Login</main>")) }
        assertThrows(IllegalStateException::class.java) { PublicBooks.list(shelf(card("/books/claim","Not a book"))) }
    }

    private fun detail(canonical:String=paid,title:String="Sample manual")=Jsoup.parse("""
        <html><head><link rel="canonical" href="$canonical"></head><body><main>
        <div class="book-layout"><section class="book-top__grid"><span class="book-format">ই-বুক</span><h1 class="book-top__title">$title</h1>
        <div class="book-byline"><span class="book-byline__name">Example author</span><span class="book-byline__name">Example publisher</span></div>
        <ul class="book-meta"><li>১০৮ পৃষ্ঠা</li><li>বাংলা</li><li>২০২৬</li></ul>
        </section><aside class="book-layout__side"><div class="price-card book-price-card"><p class="price-card__label">ই-বুক · মূল্য</p>
        <span class="price-card__final">৳১২০</span><del class="price-card__original">৳২০০</del><a href="/checkout">Buy</a></div>
        <div class="book-price-card"><p class="price-card__label">Printed</p><span class="price-card__final">৳৩০০</span></div>
        </aside><div class="book-layout__body"><section class="book-section" aria-labelledby="contents-heading">
        <h2 class=book-section__title id=contents-heading>Contents<span class=book-section__count>২</span></h2><ol class=book-toc>
        <li><span class=book-toc__num>০১</span><span class="book-toc__name">Sample heading A</span></li>
        <li><span class=book-toc__num>০২</span><span class="book-toc__name">Sample heading B</span></li></ol></section></div></div>
        <section class="more-books"><span class="book-format">Other product</span></section></main></body></html>
    """.trimIndent())

    @Test fun detailUsesOnlyPublicMetadataAndObservedFormats() {
        val data=PublicBooks.detail(paid,detail())
        assertEquals(paid,data.url)
        assertEquals("Sample manual",data.title)
        assertEquals("Example author",data.author)
        assertEquals("Example publisher",data.publisher)
        assertEquals(listOf("ই-বুক"),data.formats)
        assertEquals(listOf("১০৮ পৃষ্ঠা","বাংলা","২০২৬"),data.info)
        assertEquals(listOf(BookPrice("ই-বুক · মূল্য","৳১২০","৳২০০"),BookPrice("Printed","৳৩০০","")),data.prices)
        assertEquals(listOf("Sample heading A","Sample heading B"),data.contents)
    }

    @Test fun detailRejectsCanonicalMismatchAndUnknownOrUntrustedRoute() {
        assertThrows(IllegalStateException::class.java) { PublicBooks.detail(paid,detail(free)) }
        assertThrows(IllegalStateException::class.java) { PublicBooks.detail(paid,detail("https://outside.invalid/books/example-paid")) }
        assertThrows(IllegalStateException::class.java) { PublicBooks.detail(paid,detail(title="")) }
        assertThrows(IllegalStateException::class.java) { PublicBooks.detail(paid,Jsoup.parse("<main>Log in</main>")) }
        assertThrows(IllegalArgumentException::class.java) {PublicBooks.detail("/books/checkout",detail())}
        assertThrows(IllegalArgumentException::class.java) {PublicBooks.fetch(Site.DASHBOARD)}
    }
}
