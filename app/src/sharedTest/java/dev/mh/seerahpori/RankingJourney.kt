package dev.mh.seerahpori

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.util.concurrent.CopyOnWriteArrayList

/** Navigate real native destinations. Transport serves original synthetic metadata only. */
internal fun ComposeContentTestRule.checkRankingJourney() {
    val reads=CopyOnWriteArrayList<String>()
    val outside=CopyOnWriteArrayList<String>()
    val lib=Library(LibraryState.Ready,listOf(Enrollment("Fixture course",Site.ROOT+QuizFixture.first,"",0,0)))
    var state by mutableStateOf(DashboardSnapshot(1,lib))
    val base=Site.ROOT+RankFixture.path
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,state.library,{},{outside.add(it)},{},{_,_->},{},state.generation,
            readQuizDocument={ url->
                reads.add(url)
                when(url) {
                    StudyRoutes.QUIZZES -> QuizFixture.doc()
                    base -> RankFixture.doc("six")
                    base+"&period=all" -> RankFixture.doc("all")
                    else -> error("Unexpected read")
                }
            })
    } }
    fun awaited(tag:String) = waitUntil(15000) { onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    onNodeWithTag("home-list").performScrollToNode(hasText("Quizzes"))
    onNodeWithText("Quizzes").performClick()
    awaited("course-quiz-hub")
    onNodeWithTag("course-quiz-hub").performScrollToNode(hasText("Leaderboard"))
    onNodeWithText("Leaderboard").performClick()
    awaited("enrolled-leaderboard")
    onNodeWithText(RankFixture.summary).assertExists()
    onNodeWithText(RankFixture.stage("six")).assertExists()
    onNodeWithText("গত ৬ মাস").assertIsSelected()
    onNodeWithText("সর্বকাল").performClick()
    waitUntil(15000) { onAllNodesWithText(RankFixture.stage("all")).fetchSemanticsNodes().isNotEmpty() }
    onNodeWithText("সর্বকাল").assertIsSelected()
    onNodeWithTag("enrolled-leaderboard").performScrollToNode(hasTestTag("ranking-to-quizzes"))
    onNodeWithTag("ranking-to-quizzes").performClick()
    awaited("course-quiz-hub")
    runOnIdle { assertEquals(listOf(StudyRoutes.QUIZZES,base,base+"&period=all",StudyRoutes.QUIZZES),reads.toList());assertTrue(outside.isEmpty()) }
    onNodeWithTag("course-quiz-hub").performScrollToNode(hasText("Leaderboard"))
    onNodeWithText("Leaderboard").performClick()
    awaited("enrolled-leaderboard")
    runOnIdle { state=state.signOut() }
    onNodeWithTag("enrolled-leaderboard").assertDoesNotExist()
    onNodeWithText(RankFixture.summary).assertDoesNotExist()
    runOnIdle { assertEquals(5,reads.size);assertTrue(outside.isEmpty()) }
}
