package dev.mh.seerahpori

import android.os.Bundle
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private fun ComposeContentTestRule.requireMissingInBookList(container:SemanticsNodeInteraction,matcher:SemanticsMatcher) {
    val failure=try { container.performScrollToNode(matcher);null } catch(e:AssertionError){e}
    assertTrue("Expected an exhaustive missing-item result; got: "+failure?.message,
        failure!=null && failure.message.orEmpty().contains("No node found that matches") && failure.message.orEmpty().contains("in scrollable container"))
    // A lazy off-screen heading is not necessarily missing. Only the completed failing traversal counts.
}

/** Anonymous public catalog pages only. Never follow a buy, claim, reader, chapter or download URL. */
@RunWith(AndroidJUnit4::class)
class BookContentsDisclosureDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun longAndShortPublicContentsFromBooksThroughBack() {
        val catalog=PublicBooks.list(PublicBooks.fetch(Site.BOOKS))
        val long=catalog.single { it.url==Site.BOOKS+"/kom-khoroche-makkah-madina" }
        val short=catalog.single { it.url==Site.BOOKS+"/rasul-pbuh-er-business-strategy" }
        fun wait(tag:String)=ui.waitUntil(35000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        fun report(line:String)=InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply { putString("stream",line+"\n") })
        val detail=ui.onNodeWithTag("public-book-detail")
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("Books"));ui.onNodeWithText("Books").performClick()
        wait("public-book-search")
        for (book in listOf(long,short)) {
            val page=PublicBooks.fetch(book.url)
            val section=page.select("section.book-section[aria-labelledby=contents-heading]").single()
            val first=section.children().single { it.tagName()=="ol" }.select("li > span.book-toc__name").map { it.text() }
            assertTrue(first.isNotEmpty())
            val more=section.children().filter { it.tagName()=="details" }
            val query=book.title.substringBefore(' ');assertTrue(query.isNotBlank() && query!=book.title)
            val search=ui.onNodeWithTag("public-book-search");search.performTextClearance();search.performTextInput(query)
            ui.onNodeWithTag("public-book-list").performScrollToNode(hasText(book.title));ui.onNodeWithText(book.title).performClick()
            wait("public-book-detail")
            detail.performScrollToNode(hasText(first.size.toString()+". "+first.last()))
            if(book==long) {
                val disclosure=more.single();assertFalse(disclosure.hasAttr("open"))
                val label=disclosure.select("summary").single().text()
                val extra=disclosure.select("ol > li > span.book-toc__name").map { it.text() }
                assertTrue(extra.isNotEmpty())
                val toggle=ui.onNodeWithTag("book-contents-toggle")
                val last=(first.size+extra.size).toString()+". "+extra.last()
                ui.requireMissingInBookList(detail,hasText(last))
                detail.performScrollToNode(hasTestTag("book-contents-toggle"));toggle.assertTextContains(label).performClick()
                detail.performScrollToNode(hasText(last));ui.onNodeWithText(last).assertHasNoClickAction()
                detail.performScrollToNode(hasTestTag("book-contents-toggle"));toggle.assertTextContains("Hide additional chapters").performClick()
                toggle.assertTextContains(label)
                ui.requireMissingInBookList(detail,hasText(last))
                // Collapsing the table returns the next book controls to reach without a reader or claim.
                val related=page.select("main > section.more-books h2").single().text()
                detail.performScrollToNode(hasText(related));ui.onNodeWithText(related).assertExists()
                report("Actual public long table: "+first.size+" initially, "+extra.size+" behind the website disclosure; last chapter passive; collapsed back to related books")
            } else {
                assertTrue(more.isEmpty());ui.requireMissingInBookList(detail,hasTestTag("book-contents-toggle"))
                report("Actual public short table: "+first.size+" chapters, no website disclosure, no app toggle")
            }
            ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() };wait("public-book-search")
            search.assertTextContains(query)
        }
    }
}
