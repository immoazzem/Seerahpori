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

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PendingAccountScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val launches=mutableListOf<String>()
    private var status by mutableStateOf(LibraryState.Checking)
    private fun start() {
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(status),{}, { launches.add(it) },{},{_,_->},{})
        } }
    }
    @Test fun homeHasAStatusButNoLoginActionUntilGuestIsConfirmed() {
        start()
        assertTrue("A pending read is not a signed-out decision",
            ui.onAllNodes(hasTestTag("my-courses") and hasClickAction()).fetchSemanticsNodes().isEmpty())
        ui.onNodeWithText("Checking your courses…").assertIsDisplayed()
        ui.onNodeWithText("Sign in").assertDoesNotExist()
        // A failed read keeps the explicit retry and secondary recovery path, not the guest card.
        ui.runOnIdle { status=LibraryState.Unavailable }
        ui.onNodeWithTag("my-courses").assertDoesNotExist()
        ui.onNodeWithText("Couldn’t load your courses").assertExists()
        ui.onNodeWithText("Check your connection and retry").assertExists()
        ui.onNodeWithText("Sign in again").assertExists()
        ui.runOnIdle { status=LibraryState.SignedOut }
        ui.onNode(hasTestTag("my-courses") and hasClickAction()).assertIsDisplayed().performClick()
        ui.runOnIdle { assertEquals(listOf(Site.DASHBOARD),launches) }
    }
    @Test fun settingsDoesNotCallAnUnknownAccountSignedOut() {
        start()
        ui.onNodeWithText("Settings").performClick()
        val guest="Sign in with your phone or email"
        ui.onNodeWithText(guest).assertDoesNotExist()
        ui.onNodeWithText("Checking account status…").assertExists()
        ui.runOnIdle { status=LibraryState.Unavailable }
        ui.onNodeWithText(guest).assertDoesNotExist()
        ui.onNodeWithText("Couldn’t check account status").assertExists()
        ui.runOnIdle { status=LibraryState.Ready }
        ui.onNodeWithText("Profile and sign-in details").assertExists()
        ui.runOnIdle { status=LibraryState.SignedOut }
        ui.onNodeWithText(guest).assertExists()
        ui.runOnIdle { assertTrue(launches.isEmpty()) }
    }
    @Test fun publicGuideOnlyAsksAConfirmedGuestToSignIn() {
        start()
        ui.onNodeWithTag("home-list").performScrollToNode(hasTestTag("course-0"))
        ui.onNodeWithTag("course-0").performClick()
        val guest="Sign in to see all the lessons in your course."
        for(s in listOf(LibraryState.Checking,LibraryState.Unavailable,LibraryState.Ready)) {
            ui.runOnIdle { status=s }
            ui.onNodeWithTag("lesson-0").assertExists()
            ui.onNodeWithText(guest).assertDoesNotExist()
        }
        ui.runOnIdle { status=LibraryState.SignedOut }
        ui.onNodeWithText(guest).assertExists()
        ui.runOnIdle { assertTrue(launches.isEmpty()) }
    }
}
