package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.*

internal fun ComposeContentTestRule.checkPublicPracticeJourney() {
    val reads=CopyOnWriteArrayList<String>()
    val external=CopyOnWriteArrayList<String>()
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.add(it)},{},{_,_->},{},
            loadPublicPractice={ route ->
                reads.add(route)
                PublicServices.practice(if(reads.size==1) PublicPracticeFixture.doc() else PublicPracticeFixture.doc(1,2))
            })
    } }
    fun waitTag(tag:String)=waitUntil(15000) { onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    val list=onNodeWithTag("public-practice-preview")
    fun choice(group:String,i:Int):SemanticsNodeInteraction {
        val tag="practice-$group-$i"
        list.performScrollToNode(hasTestTag(tag))
        return onNodeWithTag(tag)
    }
    fun summary(expected:String) {
        list.performScrollToNode(hasTestTag("practice-local-summary"))
        onNodeWithTag("practice-local-summary").assertTextEquals(expected)
    }
    onNodeWithTag("home-list").performScrollToNode(hasText("Practice"))
    onNodeWithText("Practice").performClick()
    waitTag("public-practice-preview")
    choice("difficulty",0).assertIsSelected()
    choice("length",0).assertIsSelected()
    choice("difficulty",3).performClick()
    choice("length",1).performClick()
    choice("difficulty",3).assertIsSelected()
    choice("difficulty",0).assertIsNotSelected()
    choice("length",1).assertIsSelected()
    choice("length",0).assertIsNotSelected()
    summary("Advanced · 20 questions")
    list.performScrollToNode(hasText("An account may be created or linked."))
    onNodeWithText("An account may be created or linked.").assertExists()
    onNodeWithText("Start attempt").assertDoesNotExist()
    runOnIdle { assertEquals(listOf(Site.QUIZ),reads.toList()); assertTrue(external.isEmpty()) }
    // Refresh revalidates the published options; use the newly advertised default,
    // not an index remembered from the previous document.
    onNodeWithContentDescription("Refresh").performClick()
    waitUntil(15000) { reads.size==2 && onAllNodesWithTag("public-practice-preview").fetchSemanticsNodes().isNotEmpty() }
    summary("Easy · 50 questions")
    onNodeWithTag("public-services-official").performClick()
    runOnIdle { assertEquals(listOf(Site.QUIZ),external.toList());assertEquals(2,reads.size) }
}
