package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*

/** Only invented public labels. The refresh changes the selected listing, never provider account state. */
internal object BookContentsFixture {
    fun row(n:Int,name:String)="<li><span class=book-toc__num>"+n+"</span><span class=book-toc__name>"+name+"</span></li>"
    fun page(open:Boolean=false) = PublicBookMetadataFixture.detail().also { doc ->
        val section=doc.selectFirst("#contents-heading")!!.parent()!!
        section.selectFirst("ol")!!.html(row(1,"Initial sample heading"))
        section.selectFirst("h2")!!.append("<span class=book-section__count>৩</span>")
        val flag=if(open) " open" else ""
        section.append("<details class=book-toc__more"+flag+"><summary>আরও ২টি অধ্যায় দেখুন</summary>"+
            "<ol class=book-toc start=2>"+row(2,"Second sample heading")+row(3,"Last sample heading")+"</ol></details>")
    }
}

internal fun ComposeContentTestRule.checkBookContentsWithdrawal() {
    val f=PublicBookMetadataFixture
    val edition=AtomicInteger(0)
    val reads=CopyOnWriteArrayList<String>()
    val links=CopyOnWriteArrayList<String>()
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{links.add(it)},{},{_,_->},{},
            loadPublicBookList={url -> check(url==Site.BOOKS);reads.add(url);PublicBooks.list(f.shelf())},
            loadPublicBookDetail={url ->
                check(url==f.url);reads.add(url)
                val doc=BookContentsFixture.page()
                if(edition.get()==1) {
                    val extra=doc.selectFirst("details ol")!!
                    extra.children().last()!!.remove()
                    extra.selectFirst(".book-toc__name")!!.text("New additional chapter")
                    doc.selectFirst("details summary")!!.text("আরও ১টি অধ্যায় দেখুন")
                    doc.selectFirst(".book-section__count")!!.text("২")
                } else if(edition.get()==2) {
                    doc.selectFirst("details.book-toc__more")!!.remove()
                    doc.selectFirst(".book-section__count")!!.text("১")
                    doc.selectFirst("ol.book-toc .book-toc__name")!!.text("Revised first chapter")
                }
                PublicBooks.detail(url,doc)
            })
    } }
    fun waitFor(tag:String)=waitUntil(18000) { onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    val list=onNodeWithTag("public-book-detail")
    onNodeWithTag("home-list").performScrollToNode(hasText("Books"));onNodeWithText("Books").performClick()
    waitFor("public-book-search");onNodeWithTag("public-book-search").performTextInput("practice 12")
    onNodeWithText(f.title).performClick();waitFor("public-book-detail")
    list.performScrollToNode(hasTestTag("book-contents-toggle"))
    val toggle=onNodeWithTag("book-contents-toggle")
    toggle.assertTextContains("আরও ২টি অধ্যায় দেখুন").performClick()
    list.performScrollToNode(hasText("3. Last sample heading"));onNodeWithText("3. Last sample heading").assertHasNoClickAction()
    runOnIdle { assertEquals(listOf(Site.BOOKS,f.url),reads.toList());assertTrue(links.isEmpty());edition.set(1) }
    onNodeWithContentDescription("Refresh").performClick()
    waitUntil(18000) { reads.count{it==f.url}==2 };waitFor("public-book-detail")
    list.performScrollToNode(hasTestTag("book-contents-toggle"))
    toggle.assertTextContains("আরও ১টি অধ্যায় দেখুন")
    toggle.performClick();list.performScrollToNode(hasText("2. New additional chapter"))
    runOnIdle {edition.set(2)}
    onNodeWithContentDescription("Refresh").performClick()
    waitUntil(18000) { reads.count{it==f.url}==3 };waitFor("public-book-detail")
    list.performScrollToNode(hasText("1. Revised first chapter"))
    toggle.assertDoesNotExist();onNodeWithText("3. Last sample heading").assertDoesNotExist()
    onNodeWithContentDescription("Back").performClick();waitFor("public-book-search")
    onNodeWithTag("public-book-search").assertTextContains("practice 12")
    runOnIdle {assertEquals(listOf(Site.BOOKS,f.url,f.url,f.url),reads.toList());assertTrue(links.isEmpty())}
}
