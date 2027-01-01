package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.semantics.*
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
    @Test fun namedOriginalGuestObservation() = journey(false)
    @Test fun separateGuestUsesVisibleScreensAndFreshPrice() = journey(true)

    private fun journey(independent:Boolean) {
        val f=PublicBookMetadataFixture
        val title=if(independent) "কম খরচে মক্কা-মদিনায় বেশি দিন থাকার হ্যাকস" else f.title
        val url=if(independent) Site.BOOKS+"/kom-khoroche-makkah-madina" else f.url
        // Only public listing identity and the previously recorded price structure.
        // No captured pages, private form inputs, network, or claim actions.
        fun literal(doc:org.jsoup.nodes.Document):String { doc.outputSettings().prettyPrint(false); return doc.outerHtml() }
        fun adapt(html:String)=html.replace(f.url.removePrefix(Site.ROOT),url.removePrefix(Site.ROOT)).replace(f.title,title)
        val shelf=AtomicInteger(); val detail=AtomicInteger(); val reads=AtomicInteger()
        val parsed=AtomicInteger(); val refused=AtomicInteger(); val external=AtomicInteger()
        fun counts()="shelf=$shelf detail=$detail summary=$reads parsed=$parsed refused=$refused external=$external"
        fun stage(s:String,block:()->Unit) {
            println("FREEQA begin mode=$independent stage=$s "+counts())
            try { block() } catch(e:Throwable) {
                val nodes=runCatching {
                    ui.onAllNodes(SemanticsMatcher("diagnostic visible text or tag") {
                        it.config.contains(SemanticsProperties.Text) || it.config.contains(SemanticsProperties.TestTag)
                    },useUnmergedTree=true).fetchSemanticsNodes(atLeastOneRootRequired=false)
                    .map { n->n.config.getOrElse(SemanticsProperties.TestTag) { "" }+":"+n.config.getOrElse(SemanticsProperties.Text) { emptyList() }.joinToString("|") { it.text } }
                    .take(75).joinToString(" ; ")
                }.getOrElse { "unavailable: "+it.javaClass.simpleName }
                println("FREEQA fail mode=$independent stage=$s "+counts()+" nodes="+nodes)
                throw AssertionError("stage=$s mode=$independent "+counts(),e)
            }
            println("FREEQA pass mode=$independent stage=$s "+counts())
        }
        ui.setContent { StudyTheme(true) {
            CompositionLocalProvider(LocalFreeBookSummary provides { b ->
                val i=reads.incrementAndGet()
                check(b.url==url && b.title==title && i<=2)
                val src=adapt(FreeBookSummaryTest.summary)
                FreeBookSummary.parse(b,Jsoup.parse(if(i==1) src else src.replace("<dd>ফ্রি","<dd>৳৫০"))).also {
                    if(it==null) refused.incrementAndGet() else parsed.incrementAndGet()
                }
            }) {
                Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.incrementAndGet()},{},{_,_->},{},
                    loadPublicBookList={ u->shelf.incrementAndGet(); check(u==Site.BOOKS)
                        if(independent) PublicBooks.shelf(Jsoup.parse(adapt(literal(f.shelf())))) else PublicBooks.shelf(f.shelf()) },
                    loadPublicBookDetail={ u->detail.incrementAndGet(); check(u==url)
                        if(independent) PublicBooks.detail(url,Jsoup.parse(adapt(literal(PublicBookTermsFixture.detail(FreeBookSummaryTest.offer,"")))))
                        else FreeBookSummaryTest.book() })
            }
        } }
        fun until(m:SemanticsMatcher)=ui.waitUntil(18000) { ui.onAllNodes(m).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
        fun shown(s:String)=ui.waitUntil(18000) { ui.onAllNodesWithText(s).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
        fun tapPreview() {
            ui.onNodeWithTag("public-book-detail").performScrollToNode(hasTestTag("free-book-summary"))
            ui.onNodeWithTag("free-book-summary").performClick()
        }
        stage("home-books-tap") {
            ui.onNodeWithTag("home-list").performScrollToNode(hasText("Books"))
            ui.onNodeWithText("Books").performClick()
        }
        stage("shelf-title") {
            if(independent) {
                until(hasTestTag("public-book-list"))
                ui.onNodeWithTag("public-book-list").performScrollToNode(hasText(title))
            }
            shown(title)
        }
        stage("shelf-title-tap") { ui.onNodeWithText(title).performClick() }
        stage("detail-edition-label") {
            if(independent) {
                until(hasTestTag("public-book-detail"))
                ui.onNodeWithTag("public-book-detail").performScrollToNode(hasTestTag("free-book-summary"))
            }
            shown("ই-বুক · মূল্য"); assertEquals(0,reads.get())
        }
        stage("open-price") { tapPreview() }
        stage("first-quote") {
            shown("Published total: ফ্রি")
            ui.onNodeWithText("Published total: ফ্রি").assertIsDisplayed()
            ui.onNodeWithText("Book price: ৳৫০").assertIsDisplayed()
            ui.onNodeWithText("Discount: -৳৫০").assertIsDisplayed()
            assertEquals(1,reads.get()); assertEquals(1,parsed.get())
        }
        stage("close-first") {
            ui.onNodeWithText("Close").performClick()
            if(independent) { until(hasTestTag("free-book-summary")); ui.onNodeWithText("Close").assertDoesNotExist() }
        }
        stage("reopen-price") { tapPreview() }
        stage("changed-quote") {
            shown("The free price for this edition could not be verified.")
            ui.onNodeWithText("The free price for this edition could not be verified.").assertIsDisplayed()
            ui.onNodeWithText("Published total: ফ্রি").assertDoesNotExist()
            ui.onNodeWithText("Book price: ৳৫০").assertDoesNotExist()
            ui.onNodeWithText("Discount: -৳৫০").assertDoesNotExist()
        }
        stage("close-second-and-back") { ui.onNodeWithText("Close").performClick(); ui.onNodeWithContentDescription("Back").performClick() }
        stage("returned-to-shelf") { shown(title); ui.onNodeWithTag("public-book-list").assertExists() }
        stage("returned-to-home") {
            ui.onNodeWithContentDescription("Back").performClick()
            until(hasTestTag("home-list"))
            assertEquals(1,shelf.get()); assertEquals(1,detail.get()); assertEquals(2,reads.get())
            assertEquals(1,parsed.get()); assertEquals(1,refused.get()); assertEquals(0,external.get())
        }
    }
}
