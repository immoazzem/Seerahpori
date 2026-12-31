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
    @Test fun catalogGuideStaysOffEditionsAndDisappearsAfterWithdrawal() = journey(false)
    @Test fun historicalCounterFirstOnSeparateActivity() = journey(true)

    private fun journey(historical:Boolean) {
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
                    if(reads.incrementAndGet()==1) d.selectFirst("main")!!.prepend(hero)
                    d.selectFirst("a.book-card__link")!!.append("<span class='book-card__formats'><span class='book-format'>Digital only</span></span>")
                    PublicBooks.shelf(d).also { parsed.incrementAndGet() }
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
        assertEquals(1,starts.get()); assertEquals(1,reads.get()); assertEquals(1,parsed.get())
        var titleQueries=0
        var guideQueries=0
        var titles=-1
        var guides=-1
        fun title():Boolean {
            titleQueries++
            titles=ui.onAllNodesWithText(f.title).fetchSemanticsNodes().size
            return titles>0
        }
        fun introAbsent():Boolean {
            guideQueries++
            guides=ui.onAllNodesWithText(guide).fetchSemanticsNodes().size
            return guides==0
        }
        fun log(label:String,from:Long) {
            println("BOOK_REFRESH historical=$historical stage=$label ms="+((System.nanoTime()-from)/1000000L)+
                " starts="+starts.get()+" reads="+reads.get()+" parsed="+parsed.get()+
                " titleQueries=$titleQueries guideQueries=$guideQueries titles=$titles guides=$guides external="+external.get())
        }
        val tap=System.nanoTime()
        ui.onNodeWithContentDescription("Refresh").performClick()
        log("tap-returned",tap)
        if(historical) {
            val before=System.nanoTime()
            try {
                ui.waitUntil(18000) { reads.get()==2 && title() && introAbsent() }
                log("historical-exact",before)
            } catch(t:ComposeTimeoutException) {
                // Capture original state before performing any semantics query. Permit only
                // the precise refusal to enter the second callback or query either UI operand.
                log("historical-expired",before)
                assertEquals(1,starts.get()); assertEquals(1,reads.get()); assertEquals(1,parsed.get())
                assertEquals(0,titleQueries); assertEquals(0,guideQueries)
                assertEquals(-1,titles); assertEquals(-1,guides)
            }
        }
        val before=System.nanoTime()
        try {
            // Sample both UI operands on every poll, before the unchanged exact-read gate.
            ui.waitUntil(18000) {
                val found=title()
                val absent=introAbsent()
                found && absent && reads.get()==2
            }
        } finally { log("tree-observed",before) }
        assertEquals(2,starts.get()); assertEquals(2,parsed.get())
        ui.onNodeWithText("Digital only").assertExists()
        ui.onNodeWithText("Other guide").assertDoesNotExist()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithTag("home-list").assertExists()
        ui.runOnIdle { assertEquals(2,starts.get()); assertEquals(2,reads.get()); assertEquals(2,parsed.get()); assertEquals(0,external.get()) }
        log("home-verified",tap)
    }
}
