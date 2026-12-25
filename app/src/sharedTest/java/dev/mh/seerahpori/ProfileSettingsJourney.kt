package dev.mh.seerahpori

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import org.junit.Assert.*
import java.util.concurrent.CopyOnWriteArrayList

/** Actual Home → Profile destination; the provider is only read, using two invented accounts. */
internal fun ComposeContentTestRule.checkProfileSettingsJourney() {
    val reads=CopyOnWriteArrayList<String>()
    val external=CopyOnWriteArrayList<String>()
    val ready=Library(LibraryState.Ready)
    var state by mutableStateOf(DashboardSnapshot(1,ready))
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,state.library,{},{external.add(it)},{},{_,_->},{},state.generation,
            readProfileDocument={ url -> reads.add(url)
                if(reads.size==1) ProfileSettingsFixture.doc()
                else ProfileSettingsFixture.doc("Fixture learner B","b@example.invalid",emailLocked=true)
            })
    } }
    fun waitTag(tag:String)=waitUntil(15000) { onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    onNodeWithTag("home-list").performScrollToNode(hasText("Profile"))
    onNodeWithText("Profile").performClick()
    waitTag("profile-content")
    val list=onNodeWithTag("profile-content")
    onNodeWithText("Fixture learner A").assertExists()
    list.performScrollToNode(hasTestTag("profile-edit-options"))
    onNodeWithTag("profile-setting-name").assertDoesNotExist()
    onNodeWithTag("profile-edit-options").performClick()
    list.performScrollToNode(hasTestTag("profile-setting-email"))
    onNodeWithTag("profile-setting-name").assertTextEquals("Name · Edit option shown on the website")
    onNodeWithTag("profile-setting-mobile").assertTextEquals("Mobile number · Sign-in ID; cannot be changed here")
    onNodeWithTag("profile-setting-email").assertTextEquals("Email · Edit option shown on the website")
    onNodeWithText("a@example.invalid").assertDoesNotExist()
    onNodeWithText("Save").assertDoesNotExist()
    list.performScrollToNode(hasText("Show details"))
    onNodeWithText("Show details").performClick()
    onNodeWithText("a@example.invalid").assertExists()
    runOnIdle { assertEquals(listOf(StudyRoutes.PROFILE),reads.toList());assertTrue(external.isEmpty());state=state.checking() }
    onNodeWithTag("profile-content").assertDoesNotExist()
    runOnIdle { state=state.finish(state.generation,ready) }
    waitTag("profile-content")
    onNodeWithText("Fixture learner B").assertExists()
    onNodeWithText("a@example.invalid").assertDoesNotExist()
    onNodeWithText("b@example.invalid").assertDoesNotExist()
    list.performScrollToNode(hasTestTag("profile-edit-options"))
    onNodeWithTag("profile-setting-email").assertDoesNotExist()
    onNodeWithTag("profile-edit-options").performClick()
    list.performScrollToNode(hasTestTag("profile-setting-email"))
    onNodeWithTag("profile-setting-email").assertTextEquals("Email · Sign-in ID; cannot be changed here")
    runOnIdle { assertEquals(listOf(StudyRoutes.PROFILE,StudyRoutes.PROFILE),reads.toList());assertTrue(external.isEmpty());state=state.signOut() }
    onNodeWithTag("profile-content").assertDoesNotExist()
    onNodeWithText("Sign in to continue").assertExists()
}
