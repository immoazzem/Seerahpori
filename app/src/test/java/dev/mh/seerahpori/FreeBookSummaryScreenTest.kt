package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FreeBookSummaryScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun guestReviewsCurrentFreeBreakdownAndReopeningDoesNotReuseWithdrawnTotal() {
        val f=PublicBookMetadataFixture
        val reads=AtomicInteger()
        val external=AtomicInteger()
        ui.setContent { StudyTheme(true) {
            CompositionLocalProvider(LocalFreeBookSummary provides { b ->
                val src=FreeBookSummaryTest.summary
                FreeBookSummary.parse(b,Jsoup.parse(if(reads.incrementAndGet()==1) src else src.replace("<dd>ফ্রি","<dd>৳৫০")))
            }) {
                Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.incrementAndGet()},{},{_,_->},{},
                    loadPublicBookList={ u->check(u==Site.BOOKS); PublicBooks.shelf(f.shelf()) },
                    loadPublicBookDetail={ u->check(u==f.url); FreeBookSummaryTest.book() })
            }
        } }
        fun shown(s:String)=ui.waitUntil(18000) { ui.onAllNodesWithText(s).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("Books"))
        ui.onNodeWithText("Books").performClick()
        shown(f.title)
        ui.onNodeWithText(f.title).performClick()
        shown("ই-বুক · মূল্য")
        fun preview() {
            ui.onNodeWithTag("public-book-detail").performScrollToNode(hasTestTag("free-book-summary"))
            ui.onNodeWithTag("free-book-summary").performClick()
        }
        assertEquals(0,reads.get())
        preview()
        shown("Published total: ফ্রি")
        ui.onNodeWithText("Book price: ৳৫০").assertIsDisplayed()
        ui.onNodeWithText("Discount: -৳৫০").assertIsDisplayed()
        ui.onNodeWithText("Close").performClick()
        preview()
        shown("The free price for this edition could not be verified.")
        ui.onNodeWithText("Published total: ফ্রি").assertDoesNotExist()
        ui.onNodeWithText("Close").performClick()
        ui.onNodeWithContentDescription("Back").performClick()
        shown(f.title)
        ui.onNodeWithTag("public-book-list").assertExists()
        ui.runOnIdle { assertEquals(2,reads.get()); assertEquals(0,external.get()) }
    }
}
