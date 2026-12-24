package dev.mh.seerahpori

import androidx.activity.ComponentActivity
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
@Config(sdk=[35], qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PublicLearningScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private fun fixture(lead:String="A public guide")=LearningGuide("Study together",lead,
        listOf("Foundations"),listOf("100+ students"),"Challenges","Getting started",
        listOf(LearningSection("Reading","",listOf("Choose a chapter"))),
        LearningSection("Method","Daily practice",listOf("Review")),LearningSection("Vision","Steady learning"),
        "What learners say",listOf("Very clear"),listOf("Find courses" to Site.CATALOG,"Try practice" to Site.QUIZ))
    private fun tag(s:String)=ui.onNodeWithTag(s)
    private fun await(s:String) = ui.waitUntil(10000) { ui.onAllNodesWithTag(s).fetchSemanticsNodes().isNotEmpty() }

    @Test fun publicHomeOpensNativeGuideAndNestedCatalogReturnsToGuide() {
        val external=mutableListOf<String>()
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.add(it)},{},{_,_->},{}) { fixture() }
        } }
        tag("home-list").performScrollToNode(hasTestTag("home-learning")); tag("home-learning").performClick()
        await("learning-list"); ui.onNodeWithText("Study together").assertExists()
        tag("learning-courses").performScrollTo().performClick()
        ui.onNodeWithText("Course catalog").assertExists()
        ui.onNodeWithContentDescription("Back").performClick()
        await("learning-list"); tag("learning-guide").assertExists()
        ui.onNodeWithContentDescription("Back").performClick()
        tag("home-list").assertExists()
        ui.runOnIdle { assertTrue(external.isEmpty()) }
    }

    @Test fun guideShowsPublishedCopyAndOpensOfficialSourceOnlyOnTap() {
        val external=mutableListOf<String>()
        val internal=mutableListOf<String>()
        ui.setContent { StudyTheme(true) {
            PublicLearningPage({}, {internal.add(it)}, {external.add(it)}) { fixture() }
        } }
        await("learning-list")
        tag("learning-quiz").performScrollTo().performClick()
        tag("learning-list").performScrollToNode(hasText("Steady learning"))
        ui.onNodeWithText("Steady learning").assertIsDisplayed()
        tag("learning-list").performScrollToNode(hasText("Very clear"))
        ui.onNodeWithText("Very clear").assertIsDisplayed()
        ui.runOnIdle { assertEquals(listOf(Site.QUIZ),internal); assertTrue(external.isEmpty()) }
        tag("learning-source").performClick()
        ui.runOnIdle { assertEquals(listOf(PublicHelp.ROOT),external) }
    }
}
