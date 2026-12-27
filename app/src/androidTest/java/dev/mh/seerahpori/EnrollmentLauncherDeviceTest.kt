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
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Launch the real manifest Activity and its real onResume/refresh coroutine. Only the document
 * supplier is substituted when Android constructs the Activity; no network, session or Intent
 * extra is used to change its behavior. No other screen is opened. */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
@Suppress("DEPRECATION")
class EnrollmentLauncherDeviceTest {
    @get:Rule val ui=createEmptyComposeRule()

    @Test fun launcherHomeRecoversUnknownMembershipWithoutOpeningAnotherScreen() {
        val inst=InstrumentationRegistry.getInstrumentation() as MonitoringInstrumentation
        val context=inst.targetContext
        val english=StudyStore(context).english
        fun local(en:String,bn:String)=if(english) en else bn
        val refresh=local("Refresh","হালনাগাদ")
        val unknown=local("Couldn’t load your courses","কোর্স লোড করা যায়নি")
        val retry=local("Check your connection and retry","সংযোগ পরীক্ষা করে আবার চেষ্টা করুন")
        val zero=local("No enrolled courses found","কোনো কোর্স পাওয়া যায়নি")
        val f=EnrollmentHomeFixture
        val routes=CopyOnWriteArrayList<String>()
        val instances=CopyOnWriteArrayList<String>()
        val expected=listOf(Student.MINE,Student.MINE,Site.DASHBOARD,Student.MINE,Site.DASHBOARD,Student.MINE)
        val content=listOf(f.heading+f.card(f.oldTitle,"fixture-first"),f.completedTab,
            "<section class='dash__courses'></section>",f.heading,f.card(f.newTitle,"fixture-second"),f.heading+f.zero)
        val start=context.packageManager.getLaunchIntentForPackage(context.packageName)!!
        assertEquals(Intent.ACTION_MAIN,start.action)
        assertTrue(start.categories.orEmpty().contains(Intent.CATEGORY_LAUNCHER))
        assertEquals(MainActivity::class.java.name,start.component?.className)
        val external=inst.addMonitor(IntentFilter(Intent.ACTION_VIEW),null,true)
        inst.interceptActivityUsing(object:InterceptingActivityFactory {
            override fun shouldIntercept(cl:ClassLoader,name:String,intent:Intent):Boolean {
                if(name.startsWith(context.packageName+".")) instances.add(name)
                return name==MainActivity::class.java.name
            }
            override fun create(cl:ClassLoader,name:String,intent:Intent):Activity = MainActivity { route ->
                val i=routes.size
                routes.add(route)
                check(i in content.indices && route==expected[i]) { "Unexpected fixture read #"+i }
                f.doc(content[i],route)
            }
        })
        fun awaited(label:String) {
            ui.waitUntil(15000) { ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        }
        try {
            ActivityScenario.launch<MainActivity>(start).use { scenario ->
                scenario.onActivity { assertEquals(MainActivity::class.java,it.javaClass) }
                awaited(f.oldTitle)
                ui.onNodeWithTag("home-list").performScrollToNode(hasContentDescription(refresh))
                ui.onNodeWithContentDescription(refresh).performClick()
                ui.waitUntil(15000) { listOf(unknown,zero).any { label -> ui.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() } }
                assertTrue("A filtered no-courses panel was rendered as an empty enrollment list",
                    ui.onAllNodesWithText(zero).fetchSemanticsNodes().isEmpty())
                ui.onNodeWithText(unknown).assertExists()
                ui.onNodeWithText(f.oldTitle).assertDoesNotExist()
                ui.onNodeWithTag("enrolled-course").assertDoesNotExist()
                ui.onNodeWithText(retry).performClick()
                awaited(f.newTitle)
                ui.onNodeWithText(f.oldTitle).assertDoesNotExist()
                ui.onNodeWithTag("home-list").performScrollToNode(hasContentDescription(refresh))
                ui.onNodeWithContentDescription(refresh).performClick()
                awaited(zero)
                ui.onNodeWithText(f.newTitle).assertDoesNotExist()
                ui.onNodeWithTag("enrolled-course").assertDoesNotExist()
                assertEquals(expected,routes.toList())
                assertEquals(listOf(MainActivity::class.java.name),instances.toList())
                assertEquals(0,external.hits)
                println("Real launcher and three native taps: populated / unavailable / recovered / affirmative zero; six synthetic responses, one Activity.")
            }
        } finally {
            inst.useDefaultInterceptingActivityFactory()
            inst.removeMonitor(external)
        }
    }
}
