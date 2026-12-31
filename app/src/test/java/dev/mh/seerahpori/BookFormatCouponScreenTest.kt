package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
class BookFormatCouponScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun catalogShowsOnlyCurrentEditionNoticeAndWithdrawsItOnRefresh() {
        val reads=AtomicInteger()
        val external=AtomicInteger()
        val f=PublicBookMetadataFixture
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.incrementAndGet()},{},{_,_->},{},
                loadPublicBookList={ url->check(url==Site.BOOKS); PublicBooks.shelf(f.shelf()) },
                loadPublicBookDetail={ url->
                    check(url==f.url)
                    val q=if(reads.incrementAndGet()==1) BookFormatCouponTest.box(BookFormatCouponTest.toggle) else ""
                    BookFormatCouponTest.parsed(BookFormatCouponTest.group("Digital edition",q),
                        BookFormatCouponTest.group("Print edition",""))
                })
        } }
        fun shown(s:String)=ui.waitUntil(18000) { ui.onAllNodesWithText(s).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("Books"))
        ui.onNodeWithText("Books").performClick()
        shown(f.title)
        ui.onNodeWithText(f.title).performClick()
        shown("Digital edition")
        ui.onNodeWithTag("public-book-detail").performScrollToNode(hasText(BookFormatCouponTest.notice))
        ui.onNodeWithText(BookFormatCouponTest.notice).assertIsDisplayed().assertHasNoClickAction()
        ui.onNodeWithContentDescription("Refresh").performClick()
        ui.waitUntil(18000) {
            val current=ui.onAllNodesWithText("Digital edition").fetchSemanticsNodes(atLeastOneRootRequired=false)
            reads.get()==2 && current.isNotEmpty() &&
                ui.onAllNodesWithText(BookFormatCouponTest.notice).fetchSemanticsNodes(atLeastOneRootRequired=false).isEmpty()
        }
        ui.onNodeWithTag("public-book-detail").performScrollToNode(hasText("Print edition"))
        ui.onNodeWithText("Print edition").assertIsDisplayed()
        ui.onNodeWithContentDescription("Back").performClick()
        shown(f.title)
        ui.runOnIdle { assertEquals(2,reads.get()); assertEquals(0,external.get()) }
    }
}
