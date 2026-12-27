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

/** Real package launcher, enrollment resolver, Home, See all and My courses tabs. All five
 * enrollment cards are invented, and the disposable emulator must be free of site cookies.
 * The optional group reader therefore returns SignInNeeded before sending a request. */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
@Suppress("DEPRECATION")
class EnrollmentProgressLauncherDeviceTest {
    @get:Rule val ui=createEmptyComposeRule()

    @Test fun homeAndMyCoursesNeverInventCompletedOrOngoingProgress() {
        val inst=InstrumentationRegistry.getInstrumentation() as MonitoringInstrumentation
        val context=inst.targetContext
        val english=StudyStore(context).english
        fun local(en:String,bn:String)=if(english) en else bn
        val f=ProgressFixture
        val routes=CopyOnWriteArrayList<String>()
        val instances=CopyOnWriteArrayList<String>()
        val start=context.packageManager.getLaunchIntentForPackage(context.packageName)!!
        assertEquals(Intent.ACTION_MAIN,start.action)
        assertTrue(start.categories.orEmpty().contains(Intent.CATEGORY_LAUNCHER))
        assertEquals(MainActivity::class.java.name,start.component?.className)
        var cookieFree=false
        inst.runOnMainSync { cookieFree=CookieManager.getInstance().getCookie(Site.DASHBOARD).isNullOrBlank() }
        assertTrue("Use a disposable emulator without a site session",cookieFree)
        val viewFilter=IntentFilter(Intent.ACTION_VIEW).apply {
            addDataScheme("https"); addDataScheme("http")
            addCategory(Intent.CATEGORY_DEFAULT); addCategory(Intent.CATEGORY_BROWSABLE)
        }
        assertTrue(viewFilter.match(context.contentResolver,
            Intent(Intent.ACTION_VIEW,android.net.Uri.parse(Site.CATALOG)),false,"EnrollmentProgressMonitor")>=0)
        val external=inst.addMonitor(viewFilter,null,true)
        val chooser=inst.addMonitor(IntentFilter(Intent.ACTION_CHOOSER),null,true)
        inst.interceptActivityUsing(object:InterceptingActivityFactory {
            override fun shouldIntercept(cl:ClassLoader,name:String,intent:Intent):Boolean {
                if(name.startsWith(context.packageName+".")) instances.add(name)
                return name==MainActivity::class.java.name
            }
            override fun create(cl:ClassLoader,name:String,intent:Intent):Activity = MainActivity { route ->
                routes.add(route)
                check(route==Student.MINE)
                EnrollmentHomeFixture.doc(f.html(),route)
            }
        })
        val unknown=local("Progress unavailable","অগ্রগতির তথ্য পাওয়া যায়নি")
        val seeAll=local("See all","সব দেখুন")
        val ongoing=local("Ongoing · 2","চলমান · ২")
        val completed=local("Completed · 1","সম্পন্ন · ১")
        val all=local("All · 5","সব · ৫")
        fun card(title:String)=hasTestTag("enrolled-course") and hasText(title)
        try {
            ActivityScenario.launch<MainActivity>(start).use {
                ui.waitUntil(15000) { ui.onAllNodesWithText(seeAll).fetchSemanticsNodes().isNotEmpty() }
                val home=ui.onNodeWithTag("home-list")
                home.performScrollToNode(card(f.inconsistent))
                val fabricated=ui.onAllNodes(card(f.inconsistent) and hasText(local("8/8 lessons completed","৮/৮ ক্লাস সম্পন্ন"))).fetchSemanticsNodes().isNotEmpty()
                val unavailable=ui.onAllNodes(card(f.inconsistent) and hasText(unknown)).fetchSemanticsNodes().isNotEmpty()
                home.performScrollToNode(hasText(seeAll))
                ui.onNodeWithText(seeAll).performClick()
                ui.onNodeWithText(all).assertExists()
                val oldCounts=ui.onAllNodesWithText(local("Completed · 2","সম্পন্ন · ২")).fetchSemanticsNodes().isNotEmpty() &&
                    ui.onAllNodesWithText(local("Ongoing · 3","চলমান · ৩")).fetchSemanticsNodes().isNotEmpty()
                assertFalse("Home invented 8/8 from 9/8: "+fabricated+"; My courses reported two completed and three ongoing: "+oldCounts,
                    fabricated || oldCounts)
                assertTrue("Unconfirmed progress must be apparent on the course card",unavailable)
                val list=ui.onNodeWithTag("course-list")
                for(title in listOf(f.inconsistent,f.absent)) {
                    list.performScrollToNode(card(title))
                    ui.onNode(card(title)).assert(hasText(unknown)).assert(hasClickAction())
                }
                list.performScrollToIndex(0)
                ui.onNodeWithText(ongoing).performClick()
                for(title in listOf(f.started,f.fresh)) {
                    list.performScrollToNode(card(title))
                    ui.onNode(card(title)).assertExists()
                }
                list.performScrollToIndex(0)
                ui.onNodeWithText(completed).performClick()
                list.performScrollToNode(card(f.finished))
                ui.onNode(card(f.finished)).assert(hasText(local("8/8 lessons completed","৮/৮ ক্লাস সম্পন্ন")))
                ui.onNodeWithText(f.inconsistent).assertDoesNotExist()
                list.performScrollToIndex(0)
                ui.onNodeWithText(all).performClick()
                list.performScrollToNode(card(f.absent))
                ui.onNode(card(f.absent)).assert(hasText(unknown))
                assertEquals(listOf(Student.MINE),routes.toList())
                assertEquals(listOf(MainActivity::class.java.name),instances.toList())
                assertEquals(0,external.hits+chooser.hits)
                inst.sendStatus(2,android.os.Bundle().apply { putString("stream",
                    "Native Home → See all → Ongoing → Completed → All: 5 retained; 2 verified ongoing, 1 completed, 2 unknown. One invented enrollment read; no lesson, login, HTTP(S) handoff or chooser.\n") })
            }
        } finally {
            inst.useDefaultInterceptingActivityFactory()
            inst.removeMonitor(chooser)
            inst.removeMonitor(external)
        }
    }
}
