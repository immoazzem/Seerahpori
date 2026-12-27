package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class GiftCourseLinkTest {
    private fun models(anchor:String,url:String=Site.GIFT,change:(org.jsoup.nodes.Document)->Unit={}):List<DiscoveryCard> {
        val doc=Jsoup.parse("""<main><section class="gift-hero"><h1 class="courses-hero__title">Gifts</h1>
            <p class="courses-hero__lead">Choose a course</p></section>
            <article class="gift-offer"><div class="gift-offer__body">
            <span class="gift-tag">কোর্স</span><h3 class="gift-offer__title">Course A</h3>
            <div class="gift-offer__foot"><div class="gift-price"><b class="gift-price__now">৳১০</b></div>$anchor</div>
            </div></article></main>""",url)
        change(doc)
        return PublicDiscovery.parse(Site.GIFT,doc).cards
    }
    private val link="""<a class="gift-offer__more" href="/courses/sample">বিস্তারিত দেখুন</a>"""
    @Test fun aPublishedDetailsAnchorHasItsOwnMeaningEvenWithoutAGiftCheckout() {
        val plain=models("")
        assertNotEquals("A currently advertised course link must not disappear with the separate gift checkout",plain,models(link))
        assertNull(models(link).single().gift)
    }
    @Test fun unavailableOrMisboundCourseLinksDoNotProduceADetailsControl() {
        val unavailable=models("")
        for(raw in listOf("/books/sample","/courses/checkout","//example.org/courses/sample","/courses/sample?buy=1","/bundles/sample","/courses/sample#quiz")) {
            assertEquals(unavailable,models(link.replace("/courses/sample",raw)))
        }
        for(attr in listOf("hidden","inert","aria-disabled='true'","style='display: none'","download","onclick='ignored()'")) {
            assertEquals(unavailable,models(link.replace("<a ","<a "+attr+" ")))
        }
        assertEquals(unavailable,models(link+link))
        assertEquals(unavailable,models("<form>"+link+"</form>"))
        assertEquals(unavailable,models(link,Site.GIFT+"?from=other"))
    }
    @Test fun ambiguousProductCardsAndNonCourseTagsCannotSelectANativeCourse() {
        val ambiguous=models(link) { doc -> val card=doc.select("article.gift-offer").single();card.after(card.clone()) }
        assertEquals(2,ambiguous.size);assertTrue(ambiguous.all { it.giftCourse==null })
        val book=models(link) { doc -> doc.select(".gift-tag").single().text("বই") }
        assertNull(book.single().giftCourse)
        val hidden=models(link) { doc -> doc.select(".gift-offer__foot").single().attr("aria-hidden","true") }
        assertNull(hidden.single().giftCourse)
    }
    @Test fun invalidRestoredRouteOrChangedGiftLabelStopsBeforeTheCatalogRead() {
        val gift=models(link).single()
        val choice=requireNotNull(gift.giftCourse)
        val shelf=DiscoveryInfo(Site.GIFT,"Gifts","",listOf(gift),emptyList())
        val bad=choice.copy(url=Site.ROOT+"/courses/sample?buy=1")
        assertNull(bad.read({error("Invalid restored item must not read shelf")},{error("No catalog read")},{error("No detail read")}))
        assertNull(choice.read({shelf.copy(route=Site.SCHOLARSHIP)},{error("No catalog read")},{error("No detail read")}))
        assertNull(choice.read({shelf.copy(cards=listOf(gift.copy(title="Someone else")))},{error("No catalog read")},{error("No detail read")}))
        assertNull(choice.read({shelf.copy(cards=listOf(gift,gift))},{error("Duplicate gift must not read catalog")},{error("No detail read")}))
    }
    @Test fun duplicateCourseWrongKindAndCrossedResponseAreNeverRendered() {
        val gift=models(link).single()
        val choice=requireNotNull(gift.giftCourse)
        val shelf=DiscoveryInfo(Site.GIFT,"Gifts","",listOf(gift),emptyList())
        val row=PublicCourse(choice.url,choice.title,"","৳৮০","","",false,"")
        for(items in listOf(listOf(row,row),listOf(row.copy(bundle=true)),listOf(row.copy(title="Not Course A")))) {
            assertNull(choice.read({shelf},{PublicCourseIndex(items,emptyList())},{error("No detail read")}))
        }
        val catalog=PublicCourseIndex(listOf(row),emptyList())
        for(x in listOf(PublicCourseDetail(choice.url,choice.title,true),PublicCourseDetail(Site.CATALOG+"/other",choice.title,false))) {
            assertNull(choice.read({shelf},{catalog},{x}))
        }
    }
}
