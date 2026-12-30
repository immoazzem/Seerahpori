package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertEquals
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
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
    private val fixtureTitle="Fixture group for A"
    private val header="Course groups"
    private val footer="Browse courses ↗"

    /** The marker is placed immediately before the synthetic callback returns, not in its
     * consumer. It does not by itself prove that Dispatchers.IO delivered a result to the UI. */
    private class Probe {
        val entered=AtomicInteger()
        val exiting=AtomicInteger()
        private val origin=System.nanoTime()
        private val exitNs=AtomicLong(-1L)
        fun load(title:String, hold:CountDownLatch?=null):List<GroupLink> {
            entered.incrementAndGet()
            if(hold!=null) check(hold.await(60,TimeUnit.SECONDS))
            val value=listOf(GroupLink(title,"https://example.invalid/group"))
            exitNs.set(System.nanoTime()-origin)
            exiting.incrementAndGet()
            return value
        }
        fun counters()="calls="+entered.get()+" exits="+exiting.get()+" exitMs="+
            exitNs.get().let{if(it<0L) -1L else it/1000000L}+" elapsedMs="+(System.nanoTime()-origin)/1000000L
    }
    private fun count(label:String, unmerged:Boolean=false)=ui.onAllNodesWithText(label,useUnmergedTree=unmerged)
        .fetchSemanticsNodes(atLeastOneRootRequired=false).size
    private fun trace(phase:String,p:Probe) {
        // Never print a UI tree, arbitrary text, link, or exception. Preserve the original
        // error if an observation itself cannot be made. -1 means unknown, not absent.
        val first=p.counters()
        fun n(label:String,unmerged:Boolean=false)=runCatching{count(label,unmerged)}.getOrDefault(-1)
        val row=n(fixtureTitle)
        val displayed=when(row) {
            0 -> 0
            1 -> try { ui.onNodeWithText(fixtureTitle).assertIsDisplayed();1 } catch (_:AssertionError) {0} catch (_:Exception) {-1}
            else -> -1
        }
        val h=runCatching{ui.onNodeWithTag("course-list").fetchSemanticsNode().boundsInRoot.height.toInt()}.getOrDefault(-1)
        println("GROUP-BOUNDARY phase="+phase+" "+first+" listHeightPx="+h+" headerMerged="+n(header)+
            " headerUnmerged="+n(header,true)+" rowMerged="+row+" rowUnmerged="+n(fixtureTitle,true)+
            " rowDisplayed="+displayed+" footerMerged="+n(footer)+" emptyMerged="+n("No courses here"))
    }

    @Test fun unentitledStudentMustNotSeePreviousCourseGroupInvite() {
        val a=Library(LibraryState.Ready,listOf(Enrollment("Student A course",Site.ROOT+"/learn/example/course-a","",0,1)))
        val b=Library(LibraryState.Ready,emptyList())
        val p=Probe()
        var library by mutableStateOf(a)
        ui.setContent { StudyTheme(true) { MyCourses(library,{}, {p.load(fixtureTitle)}) } }
        try {
            // Original passive precondition and timeout. No scroll, retry, or switch to B here.
            ui.waitUntil(15000) { ui.onAllNodesWithText("Fixture group for A").fetchSemanticsNodes().isNotEmpty() }
        } catch (failure:Throwable) {
            trace("a_passive_failed_before_scroll",p)
            // A post-failure scroll is a separate diagnostic, never a substitute for the failed gate.
            val found=runCatching { ui.onNodeWithTag("course-list").performScrollToNode(hasText(fixtureTitle)) }.isSuccess
            println("GROUP-BOUNDARY phase=a_after_failure_scroll scrollFound="+found)
            trace("a_after_failure_scroll",p)
            throw failure
        }
        trace("a_passive_observed",p)
        ui.onNodeWithText("Fixture group for A").assertIsDisplayed()
        ui.runOnIdle { library=b }
        ui.onNodeWithText("No courses here").assertExists()
        ui.onNodeWithText("Fixture group for A").assertDoesNotExist()
        ui.onNodeWithText(header).assertDoesNotExist()
        assertEquals(1,p.entered.get())
        trace("b_empty_after_a",p)
    }

    @Test fun aHeldLoaderAndAnAlreadyRenderedOffscreenGroupHaveDifferentEvidence() {
        val courses=(1..12).map { i -> Enrollment("Synthetic course "+i,Site.ROOT+"/learn/sample-"+i+"/entry","",0,1) }
        var library by mutableStateOf(Library(LibraryState.Ready,courses))
        val release=CountDownLatch(1)
        val p=Probe()
        ui.setContent { StudyTheme(true) { MyCourses(library,{}, {p.load(fixtureTitle,release)}) } }
        val list=ui.onNodeWithTag("course-list")
        fun scroll(label:String) { list.performScrollToNode(hasText(label)) }
        try {
            ui.waitUntil(15000) { p.entered.get()==1 }
            scroll(footer);ui.onNodeWithText(footer).assertIsDisplayed()
            assertEquals(0,p.exiting.get());ui.onNodeWithText(header).assertDoesNotExist()
            ui.onNodeWithText(fixtureTitle).assertDoesNotExist()
            trace("control_footer_while_held",p)
        } finally { release.countDown() }
        ui.waitUntil(15000) { p.exiting.get()==1 }
        // The footer exists both before and after notice publication. Keep it in view until the
        // real list presents the returned row. This deliberate scrolling belongs to the control only.
        ui.waitUntil(15000) { scroll(footer);count(fixtureTitle)==1 }
        ui.onNodeWithText(fixtureTitle).performScrollTo().assertIsDisplayed()
        trace("control_rendered",p)
        scroll(courses.first().name);ui.onNodeWithText(courses.first().name).assertIsDisplayed()
        assertEquals(0,count(fixtureTitle));assertEquals(0,count(fixtureTitle,true))
        trace("control_offscreen_after_render",p)
        scroll(fixtureTitle);ui.onNodeWithText(fixtureTitle).assertIsDisplayed()
        trace("control_back_in_view",p)
        ui.runOnIdle { library=Library(LibraryState.Ready,emptyList()) }
        ui.onNodeWithText("No courses here").assertExists()
        ui.onNodeWithText(fixtureTitle).assertDoesNotExist()
        ui.onNodeWithText(header).assertDoesNotExist()
        assertEquals(1,p.entered.get());assertEquals(1,p.exiting.get())
        trace("control_b_empty",p)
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
