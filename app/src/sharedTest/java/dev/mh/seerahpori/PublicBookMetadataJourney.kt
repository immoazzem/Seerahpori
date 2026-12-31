package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.*

/** Real guest Shell navigation; synthetic public metadata and a recorded (never opened) official link. */
internal fun ComposeContentTestRule.checkPublicBookMetadataJourney() {
    val f=PublicBookMetadataFixture
    val reads=CopyOnWriteArrayList<String>()
    val external=CopyOnWriteArrayList<String>()
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.add(it)},{},{_,_->},{},
            loadPublicBookList={url -> check(url==Site.BOOKS); reads.add(url); PublicBooks.shelf(f.shelf())},
            loadPublicBookDetail={url -> check(url==f.url); reads.add(url); PublicBooks.detail(url,f.detail())})
    } }
    fun waitTag(tag:String)=waitUntil(15000) { onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    val home=onNodeWithTag("home-list")
    home.performScrollToNode(hasText("Books"))
    onNodeWithText("Books").performClick()
    waitTag("public-book-search")
    val search=onNodeWithTag("public-book-search")
    search.performTextInput("practice 12")
    onNodeWithText(f.subtitle).assertExists()
    onNodeWithText("Other guide").assertDoesNotExist()
    onNodeWithText(f.title).performClick()
    waitTag("public-book-detail")
    val list=onNodeWithTag("public-book-detail")
    list.performScrollToNode(hasText(f.subtitle))
    list.performScrollToNode(hasText(f.about))
    list.performScrollToNode(hasText("Second topic"))
    list.performScrollToNode(hasText("Example public biography."))
    list.performScrollToNode(hasText("Second edition"))
    list.performScrollToNode(hasText("1. Original heading"))
    runOnIdle { assertEquals(listOf(Site.BOOKS,f.url),reads.toList()); assertTrue(external.isEmpty()) }
    list.performScrollToNode(hasText("Open official book page ↗"))
    onNodeWithText("Open official book page ↗").performClick()
    runOnIdle { assertEquals(listOf(f.url),external.toList()) }
    onNodeWithContentDescription("Back").performClick()
    waitTag("public-book-search")
    onNodeWithTag("public-book-search").assertTextContains("practice 12")
    onNodeWithText("Other guide").assertDoesNotExist()
    onNodeWithContentDescription("Back").performClick()
    waitTag("home-list")
}
