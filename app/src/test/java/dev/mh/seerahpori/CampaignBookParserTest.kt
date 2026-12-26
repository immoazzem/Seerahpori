package dev.mh.seerahpori

import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class) @Config(sdk=[35])
class CampaignBookParserTest {
    private val f=CampaignBookFixture
    private fun details(rows:String=f.card(),stream:String=f.script(f.frame()))=f.info(f.doc(rows,stream)).bookDetails
    @Test fun uniquelyMatchedCardRetainsOnlyThePublicDialogFields() {
        val got=details().getValue(f.title)
        assertEquals(f.id,got.id);assertEquals("Public description",got.description)
        assertEquals("A public author",got.author);assertEquals(73,got.pages)
        assertEquals(listOf("Published highlight"),got.highlights);assertEquals(listOf("Published heading"),got.contents)
        assertEquals("A public biography",got.authorBio);assertEquals("Public publisher",got.publisher)
        assertEquals("Bangla",got.language);assertEquals("A short guide",got.subtitle)
    }
    @Test fun readerAcceptsSplitInertDataFramesButNeverExecutesOrFollowsAnything() {
        val raw=f.frame();val k=raw.length/2
        assertEquals(1,details(stream=f.script(raw.take(k))+f.script(raw.drop(k))).size)
        for(bad in listOf(f.script(raw).replace("<script>","<script src='https://outside.invalid/data'>"),
            f.script(raw).replace("self.__next_f.push(","anything("),
            f.script(raw).replace(")</script>",");buy()</script>"),
            "<script type='application/json'>{\"books\":[]}</script>",f.script("not a record"+raw)))
            assertTrue(details(stream=bad).isEmpty())
    }
    @Test fun headingsSiblingsAndAmbiguousGroupsCannotSupplyADialog() {
        for(bad in listOf(f.script(f.frame(componentHeading="Another shelf")),f.script(f.frame(wrapper="lp-other")),
            f.script(f.frame()+f.frame()),f.script(f.frame().replace("\"lp-section\"","\"other\"")))) assertTrue(details(stream=bad).isEmpty())
        val doc=f.doc();doc.select("dialog").remove()
        assertTrue(f.info(doc).bookDetails.isEmpty());assertEquals(listOf(f.title),f.info(doc).books)
    }
    @Test fun controlMustBeAnActiveSameTitleDialogNotAnotherAction() {
        val row=f.card()
        for(bad in listOf(row.replace("aria-haspopup=\"dialog\"","aria-haspopup=\"menu\""),row.replace("বিস্তারিত:","Details of other:"),
            row.replace("type=\"button\"","type=\"submit\""),row.replace("<button","<button onclick='send()'"),
            row.replace("<button","<button formaction='https://outside.invalid/checkout'"),
            row.replace("<button","<button disabled"),row.replace("<li ","<li aria-hidden='true' "),
            row.replace("</button>","<a href='/checkout'>Pay</a></button>"),
            row.replace("<button","<a href='https://outside.invalid/'").replace("</button>","</a>"),
            row.replace(f.cover,"https://outside.invalid/file"), row.replace("৳২০০","৳২০১"))) {
            assertTrue(details(bad).isEmpty())
        }
    }
    @Test fun malformedCardDoesNotSuppressOtherBookTitlesOrCampaignTerms() {
        val malformed=f.card("Broken").replace("lp-ebook__title","different")
        val current=f.info(f.doc(rows=f.card()+malformed.replace(f.cover,"/elsewhere.jpg")))
        assertEquals("Course campaign",current.title);assertEquals(listOf(f.title),current.books)
        assertEquals(setOf(f.title),current.bookDetails.keys)
    }
    @Test fun substitutedBaseOrDialogActionDoesNotConfirmMetadata() {
        val redirected=f.doc();redirected.head().appendElement("base").attr("href","https://outside.invalid/")
        assertTrue(f.info(redirected).bookDetails.isEmpty())
        val action=f.doc();action.select("dialog").single().appendElement("a").attr("href","https://outside.invalid/buy")
        assertTrue(f.info(action).bookDetails.isEmpty())
    }
    @Test fun duplicateTitlesIdsAndCoversAreNeverMatchedByPositionOrFirstWins() {
        val o=f.obj();val second=f.obj().put("title","Other title")
        assertTrue(details(f.card()+f.card()).isEmpty())
        for(items in listOf(JSONArray().put(o).put(o),JSONArray().put(o).put(second),JSONArray().put(o).put(f.obj().put("id","00000000-0000-4000-8000-000000000088"))))
            assertTrue(details(stream=f.script(f.frame(items))).isEmpty())
    }
    @Test fun anUnverifiedSecondShelfCannotBorrowAVerifiedTitleAction() {
        val doc=f.doc()
        doc.select("main").single().appendElement("section").addClass("lp-ebooks")
            .appendElement("ul").addClass("lp-ebooks__grid")
            .html(f.card().replace("<button","<a href='https://outside.invalid/buy'").replace("</button>","</a>"))
        val shown=f.info(doc)
        assertEquals(listOf(f.title,f.title),shown.books)
        assertTrue(shown.bookDetails.isEmpty())
    }
    @Test fun nestedPointerActionCannotMasqueradeAsAnInformationalDialog() {
        assertTrue(details(f.card().replace("class=\"lp-ebook__title\"","class=\"lp-ebook__title\" onpointerdown=\"pay()\"")).isEmpty())
    }
    @Test fun aSelectedBookIsResolvedOnlyAgainstTheNewResponseOnRefresh() {
        val original=f.info()
        val identity=original.bookDetails.getValue(f.title).identity
        assertEquals("Public description",original.confirmedBook(identity)?.description)
        fun fresh(o:org.json.JSONObject)=f.info(f.doc(scripts=f.script(f.frame(JSONArray().put(o)))))
        assertEquals("New public description",fresh(f.obj().put("description","New public description")).confirmedBook(identity)?.description)
        assertNull(f.info(f.doc(scripts="")).confirmedBook(identity))
        assertNull(fresh(f.obj().put("id","00000000-0000-4000-8000-000000000088")).confirmedBook(identity))
    }
    @Test fun absentOptionalMetadataIsNotInventedMalformedOrOffSiteDataIsNotShown() {
        val b=f.obj().also { it.remove("pageCount");it.remove("subtitle");it.remove("contents") }
        val got=details(stream=f.script(f.frame(JSONArray().put(b)))).getValue(f.title)
        assertNull(got.pages);assertEquals("",got.subtitle);assertTrue(got.contents.isEmpty())
        for(o in listOf(f.obj().put("coverUrl","https://outside.invalid/book.pdf"),f.obj().put("id","not-an-id"),
            f.obj().put("description","\$L32"),f.obj().put("description","<a href='/read'>Open</a>"),
            f.obj().put("contents",JSONArray().put(4)),f.obj().put("pageCount",-1),f.obj().put("checkoutUrl","https://outside.invalid/pay"))) {
            assertTrue(details(stream=f.script(f.frame(JSONArray().put(o)))).isEmpty())
        }
    }
}

