package dev.mh.seerahpori

import android.app.Activity
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.MonitoringInstrumentation
import androidx.test.runner.intercepting.InterceptingActivityFactory
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Hold only the launcher's in-memory document supplier. There is no server, login, lesson
 * request or private account. Latches tie UI assertions to the actual outstanding read. */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
@Suppress("DEPRECATION")
class PendingAccountLauncherDeviceTest {
    @get:Rule val ui=createEmptyComposeRule()

    @Test fun pendingIsNotARequestToSignInOnLaunchOrRefresh() {
        val inst=InstrumentationRegistry.getInstrumentation() as MonitoringInstrumentation
        val context=inst.targetContext
        val english=StudyStore(context).english
        fun local(en:String,bn:String)=if(english) en else bn
        val waiting=local("Checking your courses…","কোর্সের তালিকা লোড হচ্ছে…")
        val signIn=local("Sign in","লগইন করুন")
        val settingsHint=local("Sign in with your phone or email","মোবাইল নম্বর বা ইমেইল দিয়ে লগইন করুন")
        val courseHint=local("Sign in to see all the lessons in your course.","কোর্স কেনা থাকলে লগইন করে সব ক্লাস দেখুন।")
        val entered=List(2){CountDownLatch(1)}
        val release=List(2){CountDownLatch(1)}
        val routes=CopyOnWriteArrayList<String>()
        val activities=CopyOnWriteArrayList<String>()
        val f=EnrollmentHomeFixture
        val start=context.packageManager.getLaunchIntentForPackage(context.packageName)!!
        assertEquals(Intent.ACTION_MAIN,start.action)
        assertTrue(start.categories.orEmpty().contains(Intent.CATEGORY_LAUNCHER))
        assertEquals(MainActivity::class.java.name,start.component?.className)
        val external=inst.addMonitor(IntentFilter(Intent.ACTION_VIEW),null,true)
        inst.interceptActivityUsing(object:InterceptingActivityFactory {
            override fun shouldIntercept(cl:ClassLoader,name:String,intent:Intent):Boolean {
                if(name.startsWith(context.packageName+".")) activities.add(name)
                return name==MainActivity::class.java.name
            }
            override fun create(cl:ClassLoader,name:String,intent:Intent):Activity=MainActivity { route ->
                val i=routes.size
                routes.add(route)
                check(route==Student.MINE && i in entered.indices) { "Unexpected synthetic enrollment request" }
                entered[i].countDown()
                check(release[i].await(60,TimeUnit.SECONDS)) { "Fixture response was not released" }
                f.doc(if(i==0) f.heading+f.card(f.oldTitle,"fixture-on-this-device")
                    else "<h2 id='login-page-title'>Synthetic sign-in boundary</h2>",route)
            }
        })
        fun verifyPending(i:Int) {
            assertTrue("Enrollment read did not start",entered[i].await(15,TimeUnit.SECONDS))
            ui.onNodeWithTag("home-list").performScrollToIndex(0)
            assertTrue("Home offered the active guest sign-in card before the enrollment read returned",
                ui.onAllNodes(hasTestTag("my-courses") and hasClickAction()).fetchSemanticsNodes().isEmpty())
            ui.onNodeWithText(signIn).assertDoesNotExist()
            ui.onNodeWithText(waiting).assertIsDisplayed()
            ui.onNodeWithTag("enrolled-course").assertDoesNotExist()
            ui.onNodeWithText(f.oldTitle).assertDoesNotExist()
        }
        try {
            ActivityScenario.launch<MainActivity>(start).use { scenario ->
                try {
                    scenario.onActivity { assertEquals(MainActivity::class.java,it.javaClass) }
                    verifyPending(0)
                    ui.onNodeWithText(local("Settings","সেটিংস")).performClick()
                    ui.onNodeWithText(local("My account","আমার অ্যাকাউন্ট")).assertExists()
                    ui.onNodeWithText(settingsHint).assertDoesNotExist()
                    ui.onNodeWithText(local("Checking account status…","অ্যাকাউন্টের অবস্থা দেখা হচ্ছে…")).assertExists()
                    ui.onNodeWithText(local("Home","হোম")).performClick()
                    ui.onNodeWithTag("home-list").performScrollToNode(hasTestTag("course-0"))
                    ui.onNodeWithTag("course-0").performClick()
                    ui.onNodeWithTag("lesson-0").assertExists()
                    ui.onNodeWithText(courseHint).assertDoesNotExist()
                    ui.onNodeWithContentDescription(local("Back","ফিরুন")).performClick()
                    ui.onNodeWithTag("home-list").performScrollToIndex(0)
                    release[0].countDown()
                    ui.waitUntil(15000) { ui.onAllNodesWithText(f.oldTitle).fetchSemanticsNodes().isNotEmpty() }
                    ui.onNodeWithTag("enrolled-course").assertExists()
                    ui.onNodeWithText(waiting).assertDoesNotExist()
                    val refresh=local("Refresh","হালনাগাদ")
                    ui.onNodeWithTag("home-list").performScrollToNode(hasContentDescription(refresh))
                    ui.onNodeWithContentDescription(refresh).performClick()
                    verifyPending(1)
                    release[1].countDown()
                    ui.waitUntil(15000) { ui.onAllNodesWithTag("my-courses").fetchSemanticsNodes().isNotEmpty() }
                    ui.onNode(hasTestTag("my-courses") and hasClickAction()).assertIsDisplayed()
                    ui.onNodeWithText(signIn).assertExists()
                    ui.onNodeWithText(waiting).assertDoesNotExist()
                    ui.onNodeWithTag("enrolled-course").assertDoesNotExist()
                    ui.onNodeWithText(f.oldTitle).assertDoesNotExist()
                    assertEquals(listOf(Student.MINE,Student.MINE),routes.toList())
                    assertEquals(listOf(MainActivity::class.java.name),activities.toList())
                    assertEquals(0,external.hits)
                    println("Launcher: two held local reads, settings and free guide usable, one enrolled result, then signed out; zero other activities.")
                } finally { release.forEach { it.countDown() } }
            }
        } finally {
            release.forEach { it.countDown() }
            inst.useDefaultInterceptingActivityFactory()
            inst.removeMonitor(external)
        }
    }
}
