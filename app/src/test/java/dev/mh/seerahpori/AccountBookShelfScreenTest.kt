package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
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
class AccountBookShelfScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val a=StudyBook(StudyRoutes.SHELF+"/synthetic-a","Synthetic A owned","Fixture author","Fixture source")
    private val b=StudyBook(StudyRoutes.SHELF+"/synthetic-b","Synthetic B owned","","")
    private val free=AccountBookOffer(Site.BOOKS+"/synthetic-free","Synthetic free offer","","Free")
    private val more=AccountBookOffer(Site.BOOKS+"/synthetic-more","Synthetic more book","","Published price")
    private val shelf=AccountBookShelf(listOf(a),AccountBookOffers(AccountOfferState.Advertised,listOf(free)),
        PrintedOrderState.ExplicitEmpty,AccountBookOffers(AccountOfferState.Advertised,listOf(more)))
    private fun tab(name:String) {
        ui.onNodeWithTag("account-book-tabs").performScrollToNode(hasText(name))
        ui.onNodeWithText(name).performClick()
    }
    private fun awaitTag(name:String)=ui.waitUntil(15000) { ui.onAllNodesWithTag(name).fetchSemanticsNodes().isNotEmpty() }

    @Test fun nativeTabsSeparateOwnedOffersOrdersAndPublicDetailWithoutAnyClaim() {
        val reads=mutableListOf<String>()
        val official=mutableListOf<String>()
        val outside=mutableListOf<String>()
        ui.setContent { StudyTheme(true) {
            AccountBookShelfList(shelf,"",{}, {reads.add(it.url)},{official.add(it.url)},{outside.add(it)},{}) {
                url -> PublicBookDetail(url,"Synthetic public detail","","",emptyList(),emptyList(),emptyList(),emptyList())
            }
        } }
        ui.onNodeWithText(a.title).assertExists()
        ui.onNodeWithText("Read").performClick()
        ui.onNodeWithText("Open official reader ↗").performClick()
        ui.runOnIdle {
            assertEquals(listOf(a.url),reads); assertEquals(listOf(a.url),official); assertTrue(outside.isEmpty())
        }
        tab("Free offers")
        ui.onNodeWithText(free.title).assertExists()
        ui.onNodeWithText(a.title).assertDoesNotExist()
        ui.onNodeWithText("Read",exact=true).assertDoesNotExist()
        ui.onNodeWithText("Claim",exact=true).assertDoesNotExist()
        ui.onNodeWithText("View public details").performClick()
        awaitTag("public-book-detail")
        ui.onNodeWithText("Synthetic public detail").assertExists()
        ui.runOnIdle { assertTrue(outside.isEmpty()) }
        ui.onNodeWithText("Open official book page ↗").performClick()
        ui.runOnIdle { assertEquals(listOf(free.url),outside) }
        ui.onNodeWithContentDescription("Back to my books").performClick()
        ui.onNodeWithText(free.title).assertExists()
        tab("Printed orders")
        ui.onNodeWithText("No printed orders").assertExists()
        tab("More books")
        ui.onNodeWithText(more.title).assertExists()
        ui.onNodeWithText("Read",exact=true).assertDoesNotExist()
    }

    @Test fun newShelfDropsOldPublicDetailAndOwnedMetadata() {
        var current by mutableStateOf(shelf)
        val activated=mutableListOf<String>()
        ui.setContent { StudyTheme(true) {
            AccountBookShelfList(current,"",{}, {activated.add(it.url)},{},{},{}) {
                url -> PublicBookDetail(url,"Synthetic A detail","","",emptyList(),emptyList(),emptyList(),emptyList())
            }
        } }
        tab("Free offers")
        ui.onNodeWithText("View public details").performClick()
        awaitTag("public-book-detail")
        ui.runOnIdle { current=AccountBookShelf(listOf(b)) }
        ui.onNodeWithTag("public-book-detail").assertDoesNotExist()
        ui.onNodeWithText(a.title).assertDoesNotExist()
        ui.onNodeWithText(b.title).assertExists()
        ui.runOnIdle { assertTrue(activated.isEmpty()) }
    }

    @Test fun signedOutAndCheckingNeverLoadAccountBooksAndNoAccessIsAnExplicitLoadedState() {
        val loads=AtomicInteger(0)
        var library by mutableStateOf(Library(LibraryState.SignedOut))
        ui.setContent { StudyTheme(true) {
            BookShelf(library,{}, {},loadShelf={loads.incrementAndGet();AccountBookShelf(emptyList())},
                loadReader={error("No private reader request in fixture")})
        } }
        ui.onNodeWithText("Sign in to continue").assertExists()
        ui.runOnIdle { assertEquals(0,loads.get()); library=Library() }
        ui.onNodeWithTag("book-list").assertDoesNotExist()
        ui.runOnIdle { assertEquals(0,loads.get()); library=Library(LibraryState.Ready,emptyList()) }
        ui.waitUntil(15000) { ui.onAllNodesWithText("No books yet").fetchSemanticsNodes().isNotEmpty() }
        ui.runOnIdle { assertEquals(1,loads.get()); library=Library(LibraryState.SignedOut) }
        ui.onNodeWithText("No books yet").assertDoesNotExist()
        ui.onNodeWithText("Sign in to continue").assertExists()
    }
}
