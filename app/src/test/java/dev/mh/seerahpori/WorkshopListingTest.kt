package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class WorkshopListingTest {
    companion object {
        fun page(variant:String):String {
            val section="""<section class="courses container"><div class="courses-empty"><p class="courses-empty__title">None announced</p><p class="courses-empty__hint">Check later</p></div></section>"""
            return """<main><section class="courses-hero"><h1 class="courses-hero__title">Workshop schedule</h1><p class="courses-hero__lead">Public information</p></section>"""+variant.replace("LIST",section)+"</main>"
        }
    }
    private fun parse(markup:String)=PublicDiscovery.parse(Site.WORKSHOPS,Jsoup.parse(markup,Site.WORKSHOPS))
    @Test fun visiblePublisherPairIsReadableInOrder(){
        val result=parse(page("LIST"))
        assertFalse(result.workshopListingUnverified)
        assertEquals(listOf("None announced","Check later"),result.notices)
    }
    @Test fun hiddenTextOrWrapperNeverProvesNoWorkshops(){
        val src=page("LIST")
        for(markup in listOf(src.replace("<main>","<main hidden>"),src.replace("<div class","<div aria-hidden='true' class"),
            src.replace("<p class=\"courses-empty__hint","<p inert class=\"courses-empty__hint"),
            src.replace("<section class=\"courses container","<section style='display:none' class=\"courses container"))){
            val result=parse(markup)
            assertTrue(result.workshopListingUnverified); assertTrue(result.notices.isEmpty())
        }
    }
    @Test fun missingOrConflictingScheduleDoesNotShowAnEmptyState(){
        for(markup in listOf(page(""),page("LIST<article>New workshop</article>"),page("LISTLIST"),
            page("LIST").replace("Check later","<a href='/workshops/new'>Register</a>"),
            page("LIST").replace("</div>","<article>New workshop</article></div>"))){
            val result=parse(markup)
            assertTrue(result.workshopListingUnverified); assertTrue(result.notices.isEmpty()); assertTrue(result.cards.isEmpty())
        }
    }
}
