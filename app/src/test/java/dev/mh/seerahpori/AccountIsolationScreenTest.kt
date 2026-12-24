package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AccountIsolationScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun aNewProfileMustNeverInheritThePreviousProfileReveal() {
        val a=Profile("Student A","",listOf(ProfileField("Email","student-a@example.invalid",true)),"")
        val b=Profile("Student B","",listOf(ProfileField("Email","student-b@example.invalid",true)),"")
        var profile by mutableStateOf(a)
        ui.setContent { StudyTheme(true) { ProfilePage(profile,Library()) {} } }
        ui.onNodeWithText("Show details").performClick()
        ui.onNodeWithText(a.fields.single().value).assertIsDisplayed()
        ui.runOnIdle { profile=b }
        ui.onNodeWithText("Student B").assertExists()
        ui.onNodeWithText(a.fields.single().value).assertDoesNotExist()
        ui.onNodeWithText(b.fields.single().value).assertDoesNotExist()
        ui.onNodeWithText("Show details").assertIsDisplayed()
    }
    @Test fun unentitledStudentMustNotSeePreviousCourseGroupInvite() {
        val a=Library(LibraryState.Ready,listOf(Enrollment("Student A course",Site.ROOT+"/learn/example/course-a","",0,1)))
        val b=Library(LibraryState.Ready,emptyList())
        var library by mutableStateOf(a)
        ui.setContent { StudyTheme(true) {
            MyCourses(library,{}, {listOf(GroupLink("Fixture group for A","https://example.invalid/group"))})
        } }
        ui.waitUntil(15000) { ui.onAllNodesWithText("Fixture group for A").fetchSemanticsNodes().isNotEmpty() }
        ui.runOnIdle { library=b }
        ui.onNodeWithText("No courses here").assertExists()
        ui.onNodeWithText("Fixture group for A").assertDoesNotExist()
    }
    @Test fun loadingAndSignOutHidePriorCourseCard() {
        val a=Library(LibraryState.Ready,listOf(Enrollment("Synthetic A course",Site.ROOT+"/learn/example/lesson","",0,1)))
        val b=Library(LibraryState.Ready,emptyList())
        var snapshot by mutableStateOf(DashboardSnapshot(1,a))
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,snapshot.library,{},{},{},{_,_->},{},snapshot.generation)
        } }
        ui.onNodeWithText("Synthetic A course").assertExists()
        ui.runOnIdle { snapshot=snapshot.checking() }
        ui.onNodeWithText("Synthetic A course").assertDoesNotExist()
        ui.runOnIdle { snapshot=snapshot.finish(snapshot.generation,b) }
        ui.onNodeWithText("No enrolled courses found").assertExists()
        ui.onNodeWithText("Synthetic A course").assertDoesNotExist()
        ui.runOnIdle { snapshot=snapshot.signOut() }
        ui.onNodeWithText("Synthetic A course").assertDoesNotExist()
    }
}
