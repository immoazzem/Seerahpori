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
                PublicServices.practice(if(reads.size==1) PublicPracticeFixture.withFacts() else PublicPracticeFixture.doc(1,2).apply {
                    selectFirst(".cq-hero__lead")!!.text("Refreshed introduction")
                })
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
    try { waitTag("public-practice-preview") } catch (failure:ComposeTimeoutException) {
        throw AssertionError("Practice initial presentation: reads="+reads.size+
            ", service="+onAllNodesWithTag("public-services").fetchSemanticsNodes().size+
            ", preview="+onAllNodesWithTag("public-practice-preview").fetchSemanticsNodes().size,failure)
    }
    for(fact in listOf("Fixture question pool","Fixture difficulty range","Fixture repeat policy")) {
        list.performScrollToNode(hasText(fact))
        onNodeWithText(fact).assertExists()
    }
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
    try {
        // Take the UI snapshot on every poll. In a paused JVM looper, checking the
        // I/O counter first can short-circuit the Compose synchronization that schedules the read.
        waitUntil(15000) { onAllNodesWithTag("public-practice-preview").fetchSemanticsNodes().isNotEmpty() && reads.size==2 }
    } catch (failure:ComposeTimeoutException) {
        throw AssertionError("Practice refreshed presentation: reads="+reads.size+
            ", service="+onAllNodesWithTag("public-services").fetchSemanticsNodes().size+
            ", preview="+onAllNodesWithTag("public-practice-preview").fetchSemanticsNodes().size,failure)
    }
    list.performScrollToNode(hasText("Refreshed introduction"))
    onNodeWithText("Refreshed introduction").assertExists()
    onNodeWithText("Fixture question pool").assertDoesNotExist()
    onNodeWithText("About the quiz, from Seerahpori").assertDoesNotExist()
    summary("Easy · 50 questions")
    onNodeWithTag("public-services-official").performClick()
    runOnIdle { assertEquals(listOf(Site.QUIZ),external.toList());assertEquals(2,reads.size) }
}
