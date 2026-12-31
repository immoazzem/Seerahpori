package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class BookShelfGuideDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()

    @Test fun guestFilteredShelfRefreshWithdrawsOnlyTheFormatGuide() {
        val starts=AtomicInteger()
        val parsed=AtomicInteger()
        val reads=AtomicInteger()
        val external=AtomicInteger()
        val f=PublicBookMetadataFixture
        val guide="Digital access and printed deliveries are separate."
        val hero="""<section class="courses-hero"><div class="container courses-hero__inner"><h1 class="courses-hero__title">আমাদের বই</h1><p class="courses-hero__lead">$guide</p></div></section>"""
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.incrementAndGet()},{},{_,_->},{},
                loadPublicBookList={ url->
                    starts.incrementAndGet()
                    check(url==Site.BOOKS)
                    val d=f.shelf()
                    val generation=reads.incrementAndGet()
                    check(generation in 1..2)
                    if(generation==1) d.selectFirst("main")!!.prepend(hero)
                    else d.selectFirst(".book-card__subtitle")!!.text("Refreshed shelf edition")
                    d.selectFirst("a.book-card__link")!!.append("<span class='book-card__formats'><span class='book-format'>Digital only</span></span>")
                    PublicBooks.shelf(d).also { parsed.incrementAndGet() }
                },loadPublicBookDetail={ url->check(url==f.url); PublicBooks.detail(url,f.detail()) })
        } }
        fun shown(s:String)=ui.waitUntil(18000) { ui.onAllNodesWithText(s).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("Books"))
        ui.onNodeWithText("Books").performClick()
        shown(f.title)
        ui.onNodeWithText(f.subtitle).assertExists()
        ui.onNodeWithText("Refreshed shelf edition").assertDoesNotExist()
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
        assertEquals(1,starts.get()); assertEquals(1,reads.get()); assertEquals(1,parsed.get())
        val tap=android.os.SystemClock.elapsedRealtime()
        ui.onNodeWithContentDescription("Refresh").performClick()
        // Always sample the rendered generation and both independent UI operands.
        ui.waitUntil(18000) {
            val fresh=ui.onAllNodesWithText("Refreshed shelf edition").fetchSemanticsNodes().size
            val titles=ui.onAllNodesWithText(f.title).fetchSemanticsNodes().size
            val guides=ui.onAllNodesWithText(guide).fetchSemanticsNodes().size
            fresh==1 && titles==1 && guides==0 && reads.get()==2
        }
        val ms=android.os.SystemClock.elapsedRealtime()-tap
        ui.onNodeWithText(f.subtitle).assertDoesNotExist()
        ui.onNodeWithText("Digital only").assertExists()
        ui.onNodeWithTag("public-book-search").assertTextContains("Example")
        ui.onNodeWithText("Other guide").assertDoesNotExist()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithTag("home-list").assertExists()
        ui.runOnIdle {
            assertEquals(2,starts.get()); assertEquals(2,reads.get()); assertEquals(2,parsed.get()); assertEquals(0,external.get())
        }
        android.util.Log.i("SHELF_GATE","DEVICE_REFRESH ms=$ms starts=2 reads=2 parsed=2 fresh=1 titles=1 guides=0 oldSubtitle=0 external=0 home=1")
    }
}
