package dev.mh.seerahpori

import org.junit.Assert.*
import org.junit.Test

class BookContentsDisclosureTest {
    private val f=PublicBookMetadataFixture
    @Test fun aClosedContentsListDoesNotExposeFoldedOrUnrelatedRowsInItsPreview() {
        val doc=f.detail()
        val list=doc.selectFirst("#contents-heading")!!.parent()!!
        list.selectFirst("ol")!!.html("<li><span class=book-toc__num>০১</span><span class=book-toc__name>Public first chapter</span></li>")
        list.append("""<details class="book-toc__more"><summary>আরও ১টি অধ্যায় দেখুন</summary>
            <ol class=book-toc start=2><li><span class=book-toc__num>০২</span><span class=book-toc__name>Folded heading</span></li></ol></details>""")
        doc.selectFirst(".book-layout__body")!!.append("""<section class=book-section hidden><span class=book-toc__name>Not a public chapter</span></section>""")
        assertEquals(listOf("Public first chapter"),PublicBooks.detail(f.url,doc).contents)
    }

    @Test fun exactPublishedRowsAndSourceDefaultRemainSeparate() {
        val closed=PublicBooks.detail(f.url,BookContentsFixture.page())
        val open=PublicBooks.detail(f.url,BookContentsFixture.page(open=true))
        val more=closed.contentsDisclosure!!
        assertEquals(listOf("Initial sample heading"),closed.contents)
        assertEquals(listOf("Second sample heading","Last sample heading"),more.rows)
        assertEquals("আরও ২টি অধ্যায় দেখুন",more.label)
        assertFalse(more.initiallyOpen);assertTrue(open.contentsDisclosure!!.initiallyOpen)
    }

    @Test fun shiftedAmbiguousOrWithdrawnContinuationCannotSupplyExtraChapters() {
        val cases=listOf<(org.jsoup.nodes.Document)->Unit>(
            { it.selectFirst("details ol")!!.attr("start","3") },
            { it.selectFirst("details")!!.attr("hidden","") },
            { it.selectFirst("details summary")!!.attr("aria-disabled","true") },
            { it.selectFirst("details summary")!!.text("আরও ৮টি অধ্যায় দেখুন") },
            { it.selectFirst("details summary")!!.append("<button>Different action</button>") },
            { it.selectFirst("details ol li .book-toc__num")!!.text("03") },
            { it.selectFirst("details ol li")!!.attr("style","display: none") },
            { it.selectFirst("details ol li .book-toc__name")!!.wrap("<a href='/other'></a>") },
            { it.selectFirst(".book-section__count")!!.text("৭") },
            { it.selectFirst("details")!!.after(it.selectFirst("details")!!.clone()) },
            { it.selectFirst("details")!!.remove() }
        )
        cases.forEachIndexed { i,change ->
            val doc=BookContentsFixture.page();change(doc)
            val got=PublicBooks.detail(f.url,doc)
            assertEquals("preview $i",listOf("Initial sample heading"),got.contents)
            assertNull("continuation $i",got.contentsDisclosure)
        }
    }

    @Test fun malformedPrimaryCannotBecomeARealTableButOtherBookMetadataSurvives() {
        val cases=listOf<(org.jsoup.nodes.Document)->Unit>(
            { it.selectFirst("#contents-heading")!!.attr("id","unrelated") },
            { it.selectFirst("#contents-heading")!!.parent()!!.attr("inert","") },
            { val s=it.selectFirst("#contents-heading")!!.parent()!!;s.after(s.clone()) },
            { it.selectFirst("ol.book-toc .book-toc__num")!!.text("9") },
            { it.selectFirst("ol.book-toc .book-toc__name")!!.attr("hidden","") }
        )
        cases.forEach { change ->
            val doc=BookContentsFixture.page();change(doc)
            val got=PublicBooks.detail(f.url,doc)
            assertEquals(f.title,got.title);assertTrue(got.contents.isEmpty());assertNull(got.contentsDisclosure)
        }
    }

    @Test fun completeLongPublicHeadingIsKeptWithoutHiddenDescendantText() {
        val doc=BookContentsFixture.page()
        val title="Long heading ".repeat(30).trim()
        doc.selectFirst("ol.book-toc .book-toc__name")!!.text(title).append("<i hidden>Unpublished addition</i>")
        val got=PublicBooks.detail(f.url,doc)
        assertEquals(listOf(title),got.contents)
    }

    @Test fun collapsedDetailsInsideAChapterNameCannotPublishItsUnreadBodyAsThatName() {
        val doc=BookContentsFixture.page()
        doc.selectFirst("ol.book-toc .book-toc__name")!!.append(
            "<details><summary>Other section</summary><p>Not part of the published title</p></details>")
        assertEquals(listOf("Initial sample heading"),PublicBooks.detail(f.url,doc).contents)
    }
}
