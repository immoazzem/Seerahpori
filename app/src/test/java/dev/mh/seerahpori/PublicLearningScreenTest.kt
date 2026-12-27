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

    @Test fun bothCardsUseNativeCatalogAndKeepTheExactVisibleAnchorOnReturn() {
        val external=mutableListOf<String>()
        val guide=fixture().let { it.copy(method=it.method.copy(catalogLabel="See this catalog"),
            vision=it.vision.copy(catalogLabel="Join the learning journey"),voices=List(18) { i->"Learner comment "+i }) }
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.add(it)},{},{_,_->},{},
                loadPublicCourseList={ PublicCourseIndex(emptyList(),emptyList()) },loadLearning={guide})
        } }
        tag("home-list").performScrollToNode(hasTestTag("home-learning"));tag("home-learning").performClick();await("learning-list")
        fun y(id:String)=tag(id).fetchSemanticsNode().boundsInRoot.top-tag("learning-list").fetchSemanticsNode().boundsInRoot.top
        listOf("learning-method-courses" to "See this catalog","learning-vision-courses" to "Join the learning journey").forEachIndexed { index,(id,label)->
            tag("learning-list").performScrollToNode(hasTestTag(id));tag(id).performScrollTo().assertIsDisplayed().assertTextContains(label)
            val old=y(id)
            tag(id).performClick();await("public-course-search")
            if(index==0) ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() } else ui.onNodeWithContentDescription("Back").performClick()
            await("learning-list");tag(id).assertIsDisplayed()
            assertEquals("The guide must not reset to the hero on catalog Back",old,y(id),1f)
        }
        ui.onNodeWithContentDescription("Back").performClick()
        tag("home-learning").assertIsDisplayed().performClick();await("learning-list")
        ui.onNodeWithText("Study together").assertIsDisplayed() // a new visit starts at the beginning
        ui.runOnIdle { assertTrue(external.isEmpty()) }
    }

    @Test fun refreshReplacesTheFirstSectionLinkAndWithdrawsTheOtherWithoutBorrowingHero() {
        val loadCount=java.util.concurrent.atomic.AtomicInteger(0)
        val visited=mutableListOf<String>()
        val external=mutableListOf<String>()
        ui.setContent { StudyTheme(true) {
            PublicLearningPage({}, {visited.add(it)}, {external.add(it)}) {
                val old=loadCount.getAndIncrement()==0
                fixture().let { it.copy(method=it.method.copy(catalogLabel=if(old) "Original method" else "Revised method"),
                    vision=it.vision.copy(catalogLabel=if(old) "Original vision" else null)) }
            }
        } }
        await("learning-list");tag("learning-list").performScrollToNode(hasText("Original vision"))
        tag("learning-vision-courses").assertIsDisplayed()
        ui.onNodeWithContentDescription("Refresh").performClick()
        // Query Compose on every poll so Robolectric can settle the fresh revision even before
        // the background fetch increments the counter. The count and new source are both required.
        try { ui.waitUntil(10000){
            val listVisible=ui.onAllNodesWithTag("learning-list").fetchSemanticsNodes().isNotEmpty()
            listVisible && loadCount.get()>=2
        } } catch(t:Throwable) {
            throw AssertionError("Refresh did not replace the source: calls="+loadCount.get()+
                " lists="+ui.onAllNodesWithTag("learning-list").fetchSemanticsNodes().size+
                " retry="+ui.onAllNodesWithText("Retry").fetchSemanticsNodes().size,t)
        }
        tag("learning-list").performScrollToNode(hasText("Revised method"));tag("learning-method-courses").assertTextContains("Revised method")
        tag("learning-list").performScrollToNode(hasText("Steady learning"));tag("learning-vision-courses").assertDoesNotExist()
        ui.runOnIdle { assertTrue(visited.isEmpty());assertTrue(external.isEmpty()) }
    }

    @Test fun alreadyReadGuideSurvivesCatalogBackWithoutNetworkButExplicitRefreshChecksAgain() {
        val attempts=java.util.concurrent.atomic.AtomicInteger()
        val offline=java.util.concurrent.atomic.AtomicBoolean(false)
        val external=mutableListOf<String>()
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.add(it)},{},{_,_->},{},
                loadPublicCourseList={PublicCourseIndex(emptyList(),emptyList())},loadLearning={
                    val n=attempts.incrementAndGet()
                    if(offline.get()) error("Synthetic guest homepage is offline")
                    fixture().let { it.copy(method=it.method.copy(catalogLabel=if(n==1) "Initial link" else "Revised link")) }
                })
        } }
        tag("home-list").performScrollToNode(hasTestTag("home-learning"));tag("home-learning").performClick();await("learning-list")
        tag("learning-list").performScrollToNode(hasTestTag("learning-method-courses"))
        tag("learning-method-courses").performScrollTo().assertTextContains("Initial link")
        val before=tag("learning-method-courses").fetchSemanticsNode().boundsInRoot.top
        tag("learning-method-courses").performClick();await("public-course-search")
        offline.set(true)
        ui.onNodeWithContentDescription("Back").performClick()
        ui.waitUntil(10000) { attempts.get()>1 || ui.onAllNodesWithTag("learning-list").fetchSemanticsNodes().isNotEmpty() }
        assertEquals("Catalog Back must not refetch a guide the learner already opened",1,attempts.get())
        await("learning-list");tag("learning-method-courses").assertIsDisplayed()
        assertEquals(before,tag("learning-method-courses").fetchSemanticsNode().boundsInRoot.top,1f)
        // A deliberate Refresh does not keep showing stale actions when revalidation is unavailable.
        ui.onNodeWithContentDescription("Refresh").performClick()
        ui.waitUntil(10000){ ui.onAllNodesWithText("Retry").fetchSemanticsNodes().isNotEmpty() && attempts.get()==2 }
        tag("learning-list").assertDoesNotExist()
        offline.set(false);ui.onNodeWithText("Retry").performClick();await("learning-list")
        tag("learning-list").performScrollToNode(hasTestTag("learning-method-courses"))
        tag("learning-method-courses").assertTextContains("Revised link")
        ui.runOnIdle { assertEquals(3,attempts.get());assertTrue(external.isEmpty()) }
    }
}
