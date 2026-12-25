package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.*

/** Guest enters via Home, follows one actual native related-card action, and returns to the same
 * reading position and filtered catalog. Only the injected read-only catalog/detail functions run. */
internal fun ComposeContentTestRule.checkPublicRelatedBookJourney() {
    val f=PublicRelatedFixture
    val reads=CopyOnWriteArrayList<String>()
    val external=CopyOnWriteArrayList<String>()
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.add(it)},{},{_,_->},{},
            loadPublicBookList={url -> check(url==Site.BOOKS); reads.add(url); PublicBooks.list(PublicBookMetadataFixture.shelf())},
            loadPublicBookDetail={url -> reads.add(url); PublicBooks.detail(url,when(url){
                f.source->f.sourceDetail(); f.next->f.moreDetail(); else-> error("Unexpected destination") })})
    } }
    fun waitTag(s:String)=waitUntil(15000) { onAllNodesWithTag(s).fetchSemanticsNodes().isNotEmpty() }
    fun waitText(s:String)=waitUntil(15000) { onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty() }
    onNodeWithTag("home-list").performScrollToNode(hasText("Books"))
    onNodeWithText("Books").performClick()
    waitTag("public-book-search")
    onNodeWithTag("public-book-search").performTextInput("practice 12")
    onNodeWithText(f.nextTitle).assertDoesNotExist()
    onNodeWithText(PublicBookMetadataFixture.title).performClick()
    waitTag("public-book-detail")
    val list=onNodeWithTag("public-book-detail")
    list.performScrollToNode(hasText("Not in the current catalog"))
    onNodeWithText("Unlisted guide").assertIsNotEnabled()
    list.performScrollToNode(hasText(f.nextTitle))
    onNodeWithText(f.nextTitle).performClick()
    waitText("Inside the second native detail")
    onNodeWithText(f.nextTitle).assertIsDisplayed()
    onNodeWithContentDescription("Back").performClick()
    // Do not scroll to the related card here: this checks actual saved place on the original page.
    waitText("Second author")
    onNodeWithText(f.nextTitle).assertIsDisplayed()
    onNodeWithContentDescription("Back").performClick()
    waitTag("public-book-search")
    onNodeWithTag("public-book-search").assertTextContains("practice 12")
    onNodeWithText(PublicBookMetadataFixture.title).assertIsDisplayed()
    onNodeWithText(f.nextTitle).assertDoesNotExist()
    runOnIdle { assertEquals(listOf(Site.BOOKS,f.source,f.next,f.source),reads.toList()); assertTrue(external.isEmpty()) }
}
