package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class AccountBookPagesTest {
    private val a=StudyRoutes.SHELF+"/fixture-owned-a"
    private val b=StudyRoutes.SHELF+"/fixture-owned-b"
    private val free=Site.BOOKS+"/fixture-free"
    private val more=Site.BOOKS+"/fixture-more"
    private val noBooks="<p class='my-books__none'>Synthetic empty</p>"
    private val printed="<h2 class='my-books__heading'>ছাপা বইয়ের অর্ডার</h2><p class='my-books__none'>Synthetic print empty</p>"
    private fun item(url:String,title:String)="""<li class="shelf__item"><div class="shelf__body">
        <h3 class="shelf__title">$title</h3><p class="shelf__course">Synthetic author</p><p class="shelf__via">Course</p>
        <div class="shelf__links"><a class="shelf__read" href="$url">Read</a></div></div></li>"""
    private fun page(owned:String,other:String="")=Jsoup.parse("""<main class="dash">
        <header class="my-courses__head"><h1>আমার বই</h1></header>
        <h2 class="my-books__heading">ই-বুক</h2>$owned$other</main>""")
    private val freeSection="""<section class="free-shelf"><div class="free-shelf__head"><div class="free-shelf__text">
        <h2 class="free-shelf__title">Synthetic offers</h2></div></div><ul class="free-shelf__grid">
        <li class="free-book"><div class="free-book__body"><a class="free-book__title" href="$free">Free sample</a>
        <p class="free-book__sub">Sample subtitle</p><p class="free-book__price">Free</p><form class="free-book__form" method="POST">
        <button class="free-book__btn" type="submit">Claim</button></form></div></li></ul></section>"""
    private val moreSection="""<section class="locked"><h2 class="my-books__heading">আরও বই</h2>
        <ul class="locked__grid locked__grid--book"><a class="locked__item" href="$more">
        <span class="locked__body"><span class="locked__title">More sample</span><span class="locked__sub">Author</span><span class="locked__foot">
        <span class="locked__price">Published amount</span><span class="locked__cta">Details</span></span></span></a></ul></section>"""
    private fun shelf(url:String,title:String)=AccountBookPages.parse(page("<ul class='shelf'>"+item(url,title)+"</ul>"))
    private val reader=Jsoup.parse("""<h1 class="reader__title">Fixture document</h1>
        <a class="reader__tool" href="https://drive.google.com/file/d/fixture-doc/view">View</a>""")

    @Test fun ownedAndPublicOfferSectionsNeverMixAndKnownPrintedEmptyIsExplicit() {
        val s=AccountBookPages.parse(page("<ul class='shelf'>"+item(a,"Owned A")+"</ul>",freeSection+printed+moreSection))
        assertEquals(listOf(a),s.owned.map { it.url })
        assertEquals(AccountOfferState.Advertised,s.free.state)
        assertEquals(listOf(free),s.free.items.map { it.url })
        assertEquals(listOf(more),s.more.items.map { it.url })
        assertEquals(PrintedOrderState.ExplicitEmpty,s.printed)
        assertTrue(s.owned.none { it.url in listOf(free,more) })
    }
    @Test fun noEntitlementAndMissingOrUnknownSectionsAreNotInventedAsOrdersOrOffers() {
        val empty=AccountBookPages.parse(page(noBooks,freeSection))
        assertTrue(empty.owned.isEmpty())
        assertEquals(AccountOfferState.Advertised,empty.free.state)
        assertEquals(PrintedOrderState.NotReported,empty.printed)
        val unknown=AccountBookPages.parse(page(noBooks,printed.replace("<p class='my-books__none'>Synthetic print empty</p>","<article>Unmapped fake record</article>")+
            moreSection.replace(more,"/dashboard/books/fixture-bad")))
        assertEquals(PrintedOrderState.Unrecognized,unknown.printed)
        assertEquals(AccountOfferState.Unrecognized,unknown.more.state)
        assertTrue(unknown.more.items.isEmpty())
        assertThrows(SignInNeeded::class.java) { AccountBookPages.parse(Jsoup.parse("<h1 id='login-page-title'>Fake sign in</h1>")) }
        assertThrows(IllegalStateException::class.java) { AccountBookPages.parse(Jsoup.parse("<main class='dash'><h2>Other</h2></main>")) }
    }
    @Test fun revokedOrOtherAccountBookCannotReachReaderEvenIfOldCardWasCached() {
        val old=shelf(a,"Synthetic A")
        var reads=0
        assertThrows(BookAccessChanged::class.java) {
            AccountBookAccess.document(a,old,{true},{shelf(b,"Synthetic B")}) { reads++; reader }
        }
        assertEquals(0,reads)
        var refreshes=0
        assertThrows(BookAccessChanged::class.java) {
            AccountBookAccess.document(free,old,{true},{refreshes++;old}) { reads++; reader }
        }
        assertEquals(0,refreshes)
        assertEquals(0,reads)
    }
    @Test fun currentTicketMustSurviveBothRefreshAndReadBeforeAnyProviderControlsAreUsed() {
        val old=shelf(a,"Synthetic A")
        var current=true
        var reads=0
        assertThrows(SignInNeeded::class.java) {
            AccountBookAccess.document(a,old,{current},{current=false;old}) { reads++; reader }
        }
        assertEquals(0,reads)
        current=true
        assertThrows(SignInNeeded::class.java) {
            AccountBookAccess.document(a,old,{current},{old}) { reads++;current=false;reader }
        }
        assertEquals(1,reads)
    }
    @Test fun freshOwnedReaderUsesOnlyExplicitControlsAndUnknownShapeOffersNoFabricatedDocument() {
        val old=shelf(a,"Synthetic A")
        val doc=AccountBookAccess.document(a,old,{true},{old}) { url -> assertEquals(a,url); reader }
        assertEquals("Fixture document",doc.title)
        assertNull(doc.download)
        assertFalse(doc.print)
        assertThrows(ReaderControlsUnverified::class.java) {
            AccountBookAccess.document(a,old,{true},{old}) { Jsoup.parse("<h1 class='reader__title'>Known title but no explicit controls</h1>") }
        }
    }
}
