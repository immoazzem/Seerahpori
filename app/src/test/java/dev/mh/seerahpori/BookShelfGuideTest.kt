package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class BookShelfGuideTest {
    private fun hero(p:String,heading:String="আমাদের বই")="""<section class="courses-hero"><div class="container courses-hero__inner"><h1 class="courses-hero__title">$heading</h1>$p</div></section>"""
    private val lead="""<p class="courses-hero__lead">Catalog-only guidance.</p>"""
    private fun shelf(header:String):PublicBookShelf {
        val d=PublicBookMetadataFixture.shelf()
        d.selectFirst("main")!!.prepend(header)
        return PublicBooks.shelf(d)
    }
    @Test fun directPublishedIntroDoesNotBecomeEditionMetadata() {
        val result=shelf(hero(lead))
        assertEquals("Catalog-only guidance.",result.intro)
        assertEquals(2,result.books.size)
        assertTrue(result.books.all { it.formats.isEmpty() })
    }
    @Test fun unrelatedNestedDuplicatesAndWrongShelfAreNotGuides() {
        for(markup in listOf("",hero("<aside>$lead</aside>"),hero(lead+lead),hero(lead)+hero(lead),hero(lead,"Courses"))) {
            val result=shelf(markup)
            assertNull(result.intro)
            assertEquals(2,result.books.size)
        }
    }
    @Test fun hiddenOrInteractiveGuidanceIsNotAdvertised() {
        for(markup in listOf(hero(lead.replace("<p ","<p hidden ")),hero(lead).replace("<section ","<section inert "),
            hero(lead.replace("Catalog-only guidance.","<a href='/checkout'>Continue</a>")))) assertNull(shelf(markup).intro)
    }
}
