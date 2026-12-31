package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.*

/** Real native Home -> book catalog -> one detail, with invented site responses and no account. */
internal fun ComposeContentTestRule.checkPublicBookOfferJourney() {
    val f=PublicBookMetadataFixture
    val reads=CopyOnWriteArrayList<String>()
    val external=CopyOnWriteArrayList<String>()
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.add(it)},{},{_,_->},{},
            loadPublicBookList={ url->check(url==Site.BOOKS); reads.add(url); PublicBooks.shelf(f.shelf()) },
            loadPublicBookDetail={ url->check(url==f.url); reads.add(url); PublicBooks.detail(url,PublicBookTermsFixture.detail()) })
    } }
    fun waitTag(tag:String)=waitUntil(15000) { onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    onNodeWithTag("home-list").performScrollToNode(hasText("Books"))
    onNodeWithText("Books").performClick()
    waitTag("public-book-search")
    onNodeWithText(f.title).performClick()
    waitTag("public-book-detail")
    val detail=onNodeWithTag("public-book-detail")
    listOf("Save ৳৪০ (৪০%)","Available on the dashboard after payment.","Delivery quoted separately.",
        "Terms are provided by the bookstore.",
        "Confirm the terms and current price on the official site. This listing does not verify access on your account.")
        .forEach { visible->detail.performScrollToNode(hasText(visible)); onNodeWithText(visible).assertIsDisplayed() }
    onNodeWithText("Do not copy CTA").assertDoesNotExist()
    onNodeWithContentDescription("Back").performClick()
    waitTag("public-book-search")
    onNodeWithText(f.title).assertIsDisplayed()
    runOnIdle { assertEquals(listOf(Site.BOOKS,f.url),reads.toList()); assertTrue(external.isEmpty()) }
}
