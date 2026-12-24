package dev.mh.seerahpori

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import org.junit.Assert.*
import java.util.concurrent.CopyOnWriteArrayList

/** Full native entry: the course choice is local to this view, never a provider action. */
internal fun ComposeContentTestRule.checkGiftJourney() {
    val reads=CopyOnWriteArrayList<String>()
    val external=CopyOnWriteArrayList<String>()
    val ready=Library(LibraryState.Ready,emptyList())
    var state by mutableStateOf(DashboardSnapshot(1,ready))
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,state.library,{},{external.add(it)},{},{_,_->},{},state.generation,
            loadStudentService={ url ->
                reads.add(url)
                StudentServices.parse(url,SignedInGiftFixture.doc(if(reads.size==1) "Fixture course A" else "Fixture account B offer"))
            },openOfficialStudentService={external.add(it)})
    } }
    fun waitTag(tag:String)=waitUntil(15000) { onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    onNodeWithTag("home-list").performScrollToNode(hasText("Gift course catalog"))
    onNodeWithText("Gift course catalog").performClick()
    waitTag("student-service-content")
    val list=onNodeWithTag("student-service-content")
    list.performScrollToNode(hasTestTag("gift-choice-0"))
    onNodeWithTag("gift-choice-0").assertIsNotSelected().assert(hasText("Current price: ৳৪২০")).assert(hasText("Previous price: ৳৬৭০"))
    onNodeWithTag("gift-choice-0").performClick()
    onNodeWithTag("gift-choice-0").assertIsSelected()
    list.performScrollToNode(hasTestTag("gift-choice-1"))
    onNodeWithTag("gift-choice-1").performClick()
    onNodeWithTag("gift-choice-1").assertIsSelected()
    list.performScrollToNode(hasTestTag("gift-local-preview"))
    onNodeWithText("Displayed price: ৳৫১০").assertExists()
    // Tapping both radio rows did not trigger even a second read, never mind a gift or checkout.
    runOnIdle { assertEquals(listOf(SignedInGiftFixture.url),reads.toList());assertTrue(external.isEmpty());state=state.checking() }
    onNodeWithTag("gift-local-preview").assertDoesNotExist()
    runOnIdle { state=state.finish(state.generation,ready) }
    waitTag("student-service-content")
    list.performScrollToNode(hasTestTag("gift-choice-0"))
    onNodeWithTag("gift-choice-0").assert(hasText("Fixture account B offer")).assertIsNotSelected()
    onNodeWithTag("gift-local-preview").assertDoesNotExist()
    onNodeWithText("Fixture course A").assertDoesNotExist()
    runOnIdle { assertEquals(listOf(SignedInGiftFixture.url,SignedInGiftFixture.url),reads.toList());assertTrue(external.isEmpty());state=state.signOut() }
    onNodeWithTag("student-service-content").assertDoesNotExist()
    onNodeWithText("Sign in to continue").assertExists()
}
