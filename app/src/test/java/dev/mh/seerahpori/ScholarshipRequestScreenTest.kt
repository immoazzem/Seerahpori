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
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScholarshipRequestScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private fun waitFor(s:String)=ui.waitUntil(15000) { ui.onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty() }
    private fun tap(s:String)=ui.onNodeWithText(s).performClick()

    @Test fun privateHomeToRequestsToAnonymousReceivePreviewNeverOpensAFormOrGiveTab() {
        val accountReads=CopyOnWriteArrayList<String>()
        val publicReads=CopyOnWriteArrayList<String>()
        val external=mutableListOf<String>()
        var state by mutableStateOf(DashboardSnapshot(1,Library(LibraryState.Ready,emptyList())))
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,state.library,{},{external.add(it)},{},{_,_->},{},state.generation,
                loadStudentService={ route->accountReads.add(route);NoScholarshipRequests },
                openOfficialStudentService={external.add(it)},
                loadDiscovery={ url->publicReads.add(url);DiscoveryInfo(url,"Fixture receive information","Fixture overview",emptyList(),emptyList()) })
        } }
        tap("Scholarship requests");waitFor("No scholarship requests")
        ui.onNodeWithText("View scholarship options").performClick()
        waitFor("Fixture receive information")
        ui.onNodeWithTag("public-discovery").assertExists()
        ui.runOnIdle {
            assertEquals(listOf(StudyRoutes.SCHOLARSHIP_REQUESTS),accountReads.toList())
            assertEquals(listOf(Site.SCHOLARSHIP_APPLY),publicReads.toList())
            assertTrue(external.isEmpty())
            state=state.signOut()
        }
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("Sign in to continue").assertExists()
        ui.onNodeWithText("No scholarship requests").assertDoesNotExist()
        ui.runOnIdle { assertEquals(1,accountReads.size);assertTrue(external.isEmpty()) }
    }

    @Test fun accountChangeDropsEmptyStateAndDoesNotGuessPendingOrAwardedStatus() {
        val reads=AtomicInteger(0)
        val launches=mutableListOf<String>()
        var state by mutableStateOf(DashboardSnapshot(2,Library(LibraryState.Ready,emptyList())))
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,state.library,{},{launches.add(it)},{},{_,_->},{},state.generation,
                loadStudentService={ url->if(reads.incrementAndGet()==1) NoScholarshipRequests else UnverifiedStudentService(url) },
                openOfficialStudentService={ launches.add(it) })
        } }
        tap("Scholarship requests");waitFor("No scholarship requests")
        ui.runOnIdle { state=state.checking() }
        ui.onNodeWithText("No scholarship requests").assertDoesNotExist()
        ui.runOnIdle { assertEquals(1,reads.get());state=state.finish(state.generation,Library(LibraryState.Ready,emptyList())) }
        waitFor("Current service state is not verified")
        ui.onNodeWithText("View scholarship options").assertDoesNotExist()
        ui.onNodeWithText("No scholarship requests").assertDoesNotExist()
        tap("Open official service page ↗")
        ui.runOnIdle { assertEquals(listOf(StudyRoutes.SCHOLARSHIP_REQUESTS),launches);assertEquals(2,reads.get()) }
    }
}
