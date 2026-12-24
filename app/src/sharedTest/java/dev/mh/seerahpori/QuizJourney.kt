package dev.mh.seerahpori

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.util.concurrent.CopyOnWriteArrayList

/** Real Home -> native Quiz hub, with only a synthetic read transport; never follow an actual quiz URL. */
internal fun ComposeContentTestRule.checkEnrolledQuizJourney() {
    val reads=CopyOnWriteArrayList<String>()
    val launches=mutableListOf<String>()
    val a=Library(LibraryState.Ready,listOf(Enrollment("Fixture course",Site.ROOT+QuizFixture.first,"",0,0)))
    val b=Library(LibraryState.Ready,listOf(Enrollment("Other fixture",Site.ROOT+QuizFixture.first.replace(QuizFixture.slug,"other-fixture"),"",0,0)))
    var state by mutableStateOf(DashboardSnapshot(1,a))
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,state.library,{},{launches.add(it)},{},{_,_->},{},state.generation,
            readQuizDocument={ route->reads.add(route);QuizFixture.doc() })
    } }
    onNodeWithTag("home-list").performScrollToNode(hasText("Quizzes"))
    onNodeWithText("Quizzes").performClick()
    waitUntil(15000) { onAllNodesWithTag("course-quiz-hub").fetchSemanticsNodes().isNotEmpty() }
    onNodeWithText(QuizFixture.summary).assertExists()
    onNodeWithTag("course-quiz-hub").performScrollToNode(hasText(QuizFixture.progress+" ০%"))
    onNodeWithText(QuizFixture.progress+" ০%").assertExists()
    onNodeWithTag("course-quiz-hub").performScrollToNode(hasTestTag("course-next-quiz"))
    onNode(hasTestTag("course-next-quiz") and hasAnyDescendant(hasText("Fixture next"))).assertExists()
    runOnIdle {
        assertEquals(listOf(StudyRoutes.QUIZZES),reads.toList())
        assertTrue(launches.isEmpty())
        state=state.checking()
    }
    onNodeWithTag("course-quiz-hub").assertDoesNotExist()
    runOnIdle { state=state.finish(state.generation,b) }
    waitUntil(15000) { onAllNodesWithText("Quiz details unavailable").fetchSemanticsNodes().isNotEmpty() }
    onNodeWithText(QuizFixture.summary).assertDoesNotExist()
    onNodeWithTag("course-next-quiz").assertDoesNotExist()
    runOnIdle {
        assertEquals(listOf(StudyRoutes.QUIZZES,StudyRoutes.QUIZZES),reads.toList())
        assertTrue(launches.isEmpty())
    }
}
