package dev.mh.seerahpori

import android.app.Activity
import android.content.Intent
import android.content.IntentFilter
import android.webkit.CookieManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.MonitoringInstrumentation
import androidx.test.runner.intercepting.InterceptingActivityFactory
import java.util.concurrent.CopyOnWriteArrayList
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Refresh the ordinary Home twice. Only the incoming documents are fake. Even if a
 * navigation regression occurs, the instrumented process must not open a student lesson. */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
@Suppress("DEPRECATION")
class DuplicateEnrollmentLauncherDeviceTest {
    @get:Rule val ui=createEmptyComposeRule()
    private data class Observation(val full:Boolean,val partial:Boolean,val unknown:Boolean,val action:Boolean,
        val tabs:String)
    @Test fun reorderedConflictsDoNotChangeCompletionOrChooseALessonAndRefreshCanRecover() {
        val inst=InstrumentationRegistry.getInstrumentation() as MonitoringInstrumentation
        val context=inst.targetContext
        val english=StudyStore(context).english
        fun local(en:String,bn:String)=if(english) en else bn
        val f=DuplicateEnrollmentFixture
        val routes=CopyOnWriteArrayList<String>()
        val instances=CopyOnWriteArrayList<String>()
        val start=context.packageManager.getLaunchIntentForPackage(context.packageName)!!
        assertEquals(Intent.ACTION_MAIN,start.action)
        assertTrue(start.categories.orEmpty().contains(Intent.CATEGORY_LAUNCHER))
        assertEquals(MainActivity::class.java.name,start.component?.className)
        var cookieFree=false
        inst.runOnMainSync { cookieFree=CookieManager.getInstance().getCookie(Site.DASHBOARD).isNullOrBlank() }
        assertTrue("Disposable emulator without a student session required",cookieFree)
        val viewFilter=IntentFilter(Intent.ACTION_VIEW).apply {
            addDataScheme("https"); addDataScheme("http")
            addCategory(Intent.CATEGORY_DEFAULT); addCategory(Intent.CATEGORY_BROWSABLE)
        }
        assertTrue(viewFilter.match(context.contentResolver,
            Intent(Intent.ACTION_VIEW,android.net.Uri.parse(Site.CATALOG)),false,"DuplicateEnrollment")>=0)
        val monitors=listOf(inst.addMonitor(viewFilter,null,true),
            inst.addMonitor(IntentFilter(Intent.ACTION_CHOOSER),null,true),
            inst.addMonitor(ClassroomActivity::class.java.name,null,true),inst.addMonitor(LoginActivity::class.java.name,null,true))
        inst.interceptActivityUsing(object:InterceptingActivityFactory {
            override fun shouldIntercept(cl:ClassLoader,name:String,intent:Intent):Boolean {
                if(name.startsWith(context.packageName+".")) instances.add(name)
                return name==MainActivity::class.java.name
            }
            override fun create(cl:ClassLoader,name:String,intent:Intent):Activity=MainActivity { route ->
                val phase=routes.size
                routes.add(route)
                check(route==Student.MINE && phase in 0..2)
                EnrollmentHomeFixture.doc(f.html(phase),route)
            }
        })
        val seeAll=local("See all","সব দেখুন")
        val refresh=local("Refresh","হালনাগাদ")
        val unknown=local("Progress unavailable","অগ্রগতির তথ্য পাওয়া যায়নি")
        val action=local("Continue learning","ক্লাস চালিয়ে যান")
        val held=local("Next lesson unavailable. Refresh from Home to check again.","পরের ক্লাসের তথ্য পাওয়া যায়নি। হোম থেকে হালনাগাদ করুন।")
        fun count(done:Int,total:Int)=local(done.toString()+"/"+total+" lessons completed",
            done.bangla()+"/"+total.bangla()+" ক্লাস সম্পন্ন")
        fun ongoing(n:Int)=local("Ongoing · "+n,"চলমান · "+n.bangla())
        fun complete(n:Int)=local("Completed · "+n,"সম্পন্ন · "+n.bangla())
        val all=local("All · 4","সব · ৪")
        fun card(title:String)=hasTestTag("enrolled-course") and hasText(title)
        fun exists(m:SemanticsMatcher)=ui.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()
        fun awaitPhase(phase:Int) {
            ui.waitUntil(18000) { routes.size==phase+1 && exists(hasText(f.marker(phase))) }
        }
        val home=ui.onNodeWithTag("home-list")
        fun showCourses() {
            home.performScrollToNode(hasText(seeAll))
            ui.onNodeWithText(seeAll).performClick()
            ui.onNodeWithText(all).assertExists()
        }
        fun observe():Observation {
            val target=card(f.conflict)
            home.performScrollToNode(target)
            val full=exists(target and hasText(count(8,8)))
            val partial=exists(target and hasText(count(2,8)))
            val missing=exists(target and hasText(unknown))
            val clickable=exists(target and hasClickAction())
            showCourses()
            val counts=(0..4).single { exists(hasText(ongoing(it))) }.toString()+"/"+
                (0..4).single { exists(hasText(complete(it))) }.toString()
            return Observation(full,partial,missing,clickable,counts)
        }
        fun refreshHome(scenario:ActivityScenario<MainActivity>,phase:Int) {
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            home.performScrollToNode(hasContentDescription(refresh))
            ui.onNodeWithContentDescription(refresh).performClick()
            awaitPhase(phase)
        }
        try {
            ActivityScenario.launch<MainActivity>(start).use { scenario ->
                awaitPhase(0)
                val first=observe()
                refreshHome(scenario,1)
                val reversed=observe()
                val expected=Observation(false,false,true,false,"1/1")
                assertTrue("Same enrollment after reversing only the two copies: first="+first+" reversed="+reversed,
                    first==expected && reversed==expected)
                val list=ui.onNodeWithTag("course-list")
                list.performScrollToNode(card(f.conflict))
                ui.onNode(card(f.conflict)).assert(hasText(unknown)).assert(!hasClickAction()).assert(!hasText(action)).assert(hasText(held))
                    .performTouchInput { click() }
                ui.onNodeWithTag("course-list").assertExists()
                list.performScrollToNode(card(f.shared))
                ui.onNode(card(f.shared)).assert(hasText(unknown)).assert(hasText(action)).assert(hasClickAction())
                list.performScrollToIndex(0)
                ui.onNodeWithText(ongoing(1)).performClick()
                list.performScrollToNode(card(f.marker(1)))
                ui.onNode(card(f.marker(1))).assert(hasText(count(1,4))).assert(!hasClickAction())
                list.performScrollToIndex(0)
                ui.onNodeWithText(complete(1)).performClick()
                list.performScrollToNode(card(f.identical))
                ui.onNode(card(f.identical)).assert(hasText(count(4,4))).assert(hasClickAction())
                list.performScrollToIndex(0)
                ui.onNodeWithText(all).performClick()
                refreshHome(scenario,2)
                home.performScrollToNode(card(f.conflict))
                ui.onNode(card(f.conflict)).assert(hasText(count(3,8))).assert(hasText(action)).assert(hasClickAction()).assert(!hasText(held))
                home.performScrollToNode(hasText(seeAll))
                ui.onNodeWithText(seeAll).performClick()
                assertFalse("A mixed course-info/class CTA admitted a fifth enrollment",exists(hasText(local("All · 5","সব · ৫"))))
                ui.onNodeWithText(all).assertExists()
                ui.onNodeWithText(ongoing(3)).performClick()
                list.performScrollToNode(card(f.conflict))
                ui.onNode(card(f.conflict)).assert(hasText(count(3,8))).assert(hasClickAction())
                assertEquals(listOf(Student.MINE,Student.MINE,Student.MINE),routes.toList())
                assertEquals(listOf(MainActivity::class.java.name),instances.toList())
                assertTrue("No protected/external intent is appropriate",monitors.all { it.hits==0 })
                inst.sendStatus(2,android.os.Bundle().apply { putString("stream",
                    "Launcher / two Refresh taps: both duplicate orders All 4, Ongoing 1, Completed 1. An inert conflict card stayed on My courses. Agreed destination survived count conflict. Unambiguous refresh restored 3/8 and Continue; a mixed-action row did not add a fifth membership (Ongoing 3, Completed 1). Three invented reads; no lesson or sign-in.\n") })
            }
        } finally {
            inst.useDefaultInterceptingActivityFactory()
            monitors.forEach { inst.removeMonitor(it) }
        }
    }
}
