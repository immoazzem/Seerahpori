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
class BookShelfGuideScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun catalogGuideStaysOffEditionsAndDisappearsAfterWithdrawal() {
        val reads=AtomicInteger()
        val external=AtomicInteger()
        val f=PublicBookMetadataFixture
        val guide="Digital access and printed deliveries are separate."
        val hero="""<section class="courses-hero"><div class="container courses-hero__inner"><h1 class="courses-hero__title">আমাদের বই</h1><p class="courses-hero__lead">$guide</p></div></section>"""
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.incrementAndGet()},{},{_,_->},{},
                loadPublicBookList={ url->
                    check(url==Site.BOOKS)
                    val d=f.shelf()
                    if(reads.incrementAndGet()==1) d.selectFirst("main")!!.prepend(hero)
                    d.selectFirst("a.book-card__link")!!.append("<span class='book-card__formats'><span class='book-format'>Digital only</span></span>")
                    PublicBooks.shelf(d)
                },loadPublicBookDetail={ url->check(url==f.url); PublicBooks.detail(url,f.detail()) })
        } }
        fun shown(s:String)=ui.waitUntil(18000) { ui.onAllNodesWithText(s).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("Books"))
        ui.onNodeWithText("Books").performClick()
        shown(f.title)
        assertEquals("expected one current catalog-wide guide",1,ui.onAllNodesWithText(guide).fetchSemanticsNodes().size)
        ui.onNodeWithText(guide).assertIsDisplayed().assertHasNoClickAction()
        ui.onNodeWithText("Digital only").assertExists()
        ui.onNodeWithTag("public-book-search").performTextInput("Example")
        ui.onNodeWithText(f.title).performClick()
        shown("Book details")
        ui.waitUntil(18000) { ui.onAllNodesWithTag("public-book-detail").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText(guide).assertDoesNotExist()
        ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
        shown(f.title)
        ui.onNodeWithText("Other guide").assertDoesNotExist()
        ui.onNodeWithText(guide).assertExists()
        ui.onNodeWithContentDescription("Refresh").performClick()
        ui.waitUntil(18000) { reads.get()==2 && ui.onAllNodesWithText(f.title).fetchSemanticsNodes().isNotEmpty() &&
            ui.onAllNodesWithText(guide).fetchSemanticsNodes().isEmpty() }
        ui.onNodeWithText("Digital only").assertExists()
        ui.onNodeWithText("Other guide").assertDoesNotExist()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithTag("home-list").assertExists()
        ui.runOnIdle { assertEquals(2,reads.get()); assertEquals(0,external.get()) }
    }
}
