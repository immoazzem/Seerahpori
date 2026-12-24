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
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StudentServiceScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private fun intro(title:String="Fixture A program")=AffiliateIntroduction(title,"Fixture lead","Fixture note",
        listOf(AffiliateStep("1","Fixture step")),"Fixture product hint",
        listOf(AffiliateProduct("Fixture kind","Fixture product","fixture commission")),
        listOf(AffiliateQuestion("Fixture question?","Fixture answer.")),true)
    private val empty=EmptySessionAvailability("Fixture availability","Fixture subtitle","Fixture explicit empty",
        "Fixture explanation","Fixture how",listOf("Course step","Time step","Join step"),true,true)
    private fun waitText(s:String)=ui.waitUntil(15000) { ui.onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty() }
    private fun scrollTo(s:String)=ui.onNodeWithTag("student-service-content").performScrollToNode(hasText(s))
    private fun tap(s:String)=ui.onNodeWithText(s).performClick()

    @Test fun signedInHomeOpensNativeAffiliateAndSessionPagesWithoutLaunchingForms() {
        val launches=mutableListOf<String>()
        val official=mutableListOf<String>()
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.Ready,emptyList()),{},
                {launches.add(it)},{},{_,_->},{},1,
                loadStudentService={url->if(url==StudyRoutes.AFFILIATE) intro() else empty},
                openOfficialStudentService={official.add(it)})
        } }
        ui.onNodeWithTag("student-services-shortcuts").assertExists()
        tap("Affiliate program")
        waitText("Fixture A program")
        scrollTo("Published commission · fixture commission")
        ui.onNodeWithText("Published commission · fixture commission").assertExists()
        scrollTo("Show answer");tap("Show answer")
        ui.onNodeWithText("Fixture answer.").assertExists()
        ui.onNodeWithText("Apply now").assertDoesNotExist()
        ui.runOnIdle {assertTrue(launches.isEmpty());assertTrue(official.isEmpty())}
        scrollTo("Open official affiliate page ↗");tap("Open official affiliate page ↗")
        ui.runOnIdle { assertEquals(listOf(StudyRoutes.AFFILIATE),official);assertTrue(launches.isEmpty()) }
        ui.onNodeWithContentDescription("Back").performClick()
        tap("One-to-one sessions")
        waitText("Fixture explicit empty")
        scrollTo("3 · Join step")
        ui.onNodeWithText("Join step",substring=true).assertExists()
        ui.onNodeWithText("Book now").assertDoesNotExist()
        ui.runOnIdle {assertTrue(launches.isEmpty());assertEquals(1,official.size)}
    }

    @Test fun signedOutLoadingAndAccountChangeHideOldPrivatePage() {
        var state by mutableStateOf(DashboardSnapshot(1,Library(LibraryState.Ready,emptyList())))
        val reads=AtomicInteger(0)
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,state.library,{},{},{},{_,_->},{},state.generation,
                loadStudentService={ _ -> if(reads.incrementAndGet()==1) intro() else intro("Fixture B program") })
        } }
        tap("Affiliate program")
        waitText("Fixture A program")
        ui.runOnIdle { state=state.signOut() }
        ui.onNodeWithText("Fixture A program").assertDoesNotExist()
        ui.onNodeWithText("Sign in to continue").assertExists()
        ui.runOnIdle { assertEquals(1,reads.get());state=state.checking() }
        ui.onNodeWithText("Fixture A program").assertDoesNotExist()
        ui.runOnIdle {assertEquals(1,reads.get());state=state.finish(state.generation,Library(LibraryState.Ready,emptyList()))}
        waitText("Fixture B program")
        ui.onNodeWithText("Fixture A program").assertDoesNotExist()
        ui.runOnIdle {assertEquals(2,reads.get())}
    }

    @Test fun sessionActionsOnlyNavigateToNativeCoursesAndUnknownStateHasNoSlots() {
        val navigation=mutableListOf<String>()
        val official=mutableListOf<String>()
        var view by mutableStateOf<StudentServiceView>(empty)
        ui.setContent { StudyTheme(true) { StudentServiceContent(view,{navigation.add(it)},{official.add(it)}) } }
        scrollTo("Browse courses");tap("Browse courses")
        scrollTo("My courses");tap("My courses")
        ui.runOnIdle {
            assertEquals(listOf(Site.CATALOG,Student.MINE),navigation)
            assertTrue(official.isEmpty());view=UnverifiedStudentService(StudyRoutes.SESSIONS)
        }
        ui.onNodeWithText("Current service state is not verified").assertExists()
        ui.onNodeWithText("Fixture explicit empty").assertDoesNotExist()
        ui.onNodeWithText("Book now").assertDoesNotExist()
        tap("Open official service page ↗")
        ui.runOnIdle {assertEquals(listOf(StudyRoutes.SESSIONS),official)}
    }
}
