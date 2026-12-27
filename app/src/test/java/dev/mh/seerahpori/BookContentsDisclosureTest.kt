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
}
