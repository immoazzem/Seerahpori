package dev.mh.seerahpori

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import org.junit.Assert.*

internal fun ComposeContentTestRule.checkUnknownEnrollmentRefresh() {
    val f=EnrollmentHomeFixture
    val reads=mutableListOf<Pair<Int,String>>()
    val launches=mutableListOf<String>()
    var step=0
    fun read()=f.read { route ->
        reads.add(step to route)
        require(route==Student.MINE || route==Site.DASHBOARD)
        val content=when(step) {
            0 -> f.heading+f.card(f.oldTitle,"fixture-first")
            1 -> if(route==Student.MINE) f.otherHeading else "<section class='dash__courses'></section>"
            2 -> if(route==Student.MINE) f.heading else f.card(f.newTitle,"fixture-second")
            3 -> f.heading+f.zero
            else -> error("Unexpected refresh")
        }
        f.doc(content,route)
    }
    var state by mutableStateOf(DashboardSnapshot(1,read()))
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,state.library,{
            val checking=state.checking()
            step++
            state=checking.finish(checking.generation,read())
        },{ launches.add(it) },{},{_,_->},{},state.generation)
    } }
    onNodeWithTag("home-list").performScrollToNode(hasText(f.oldTitle))
    onNodeWithText(f.oldTitle).assertIsDisplayed()
    onNodeWithTag("home-list").performScrollToNode(hasContentDescription("Refresh"))
    onNodeWithContentDescription("Refresh").performClick()
    waitForIdle()
    val falseEmpty=onAllNodesWithText("No enrolled courses found").fetchSemanticsNodes().isNotEmpty()
    assertFalse("Home presented No enrolled courses found for unrelated heading / inconclusive dashboard; reads="+reads,falseEmpty)
    onNodeWithText("Couldn’t load your courses").assertExists()
    onNodeWithText(f.oldTitle).assertDoesNotExist()
    onNodeWithTag("enrolled-course").assertDoesNotExist()
    onNodeWithText("My books").assertDoesNotExist()
    onNodeWithText("Check your connection and retry").performClick()
    onNodeWithTag("home-list").performScrollToNode(hasText(f.newTitle))
    onNodeWithText(f.newTitle).assertIsDisplayed()
    onNodeWithText(f.oldTitle).assertDoesNotExist()
    onNodeWithTag("home-list").performScrollToNode(hasContentDescription("Refresh"))
    onNodeWithContentDescription("Refresh").performClick()
    onNodeWithText("No enrolled courses found").assertExists()
    onNodeWithText(f.newTitle).assertDoesNotExist()
    onNodeWithTag("enrolled-course").assertDoesNotExist()
    onNodeWithText("My books").assertExists()
    runOnIdle {
        assertEquals(listOf(0 to Student.MINE,1 to Student.MINE,1 to Site.DASHBOARD,
            2 to Student.MINE,2 to Site.DASHBOARD,3 to Student.MINE),reads)
        assertTrue(launches.isEmpty())
        println("Enrollment Home: known -> indeterminate/retry -> distinct fallback course -> explicit zero; six synthetic reads, no external launch.")
    }
}
