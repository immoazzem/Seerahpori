package dev.mh.seerahpori

import android.app.Activity
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.KeyEvent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.MonitoringInstrumentation
import androidx.test.runner.intercepting.InterceptingActivityFactory
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
@Suppress("DEPRECATION")
class GuideCourseLauncherDeviceTest {
    @get:Rule val ui=createEmptyComposeRule()

    @Test fun allThreePublicGuidesOpenTheirOwnCourseAndKeepTheLessonListPositionOnBack() {
        val inst=InstrumentationRegistry.getInstrumentation() as MonitoringInstrumentation
        val context=inst.targetContext
        val en=StudyStore(context).english
        val button=if(en) "Details" else "বিস্তারিত"
        val back=if(en) "Back" else "ফিরুন"
        val start=context.packageManager.getLaunchIntentForPackage(context.packageName)!!
        assertEquals(Intent.ACTION_MAIN,start.action)
        assertTrue(start.categories.orEmpty().contains(Intent.CATEGORY_LAUNCHER))
        assertEquals(MainActivity::class.java.name,start.component?.className)
        // Action alone does not match a VIEW carrying HTTPS data. Qualify the guard with
        // the same implicit Intent shape as Context.openOutside before tapping a guide.
        val viewFilter=IntentFilter(Intent.ACTION_VIEW).apply {
            addDataScheme("https"); addDataScheme("http")
            addCategory(Intent.CATEGORY_DEFAULT); addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val example=Intent(Intent.ACTION_VIEW,android.net.Uri.parse(Site.CATALOG+"/quran-shikhi"))
        assertTrue("The fixture must block a real public-course handoff",
            viewFilter.match(context.contentResolver,example,false,"GuideCourseMonitor")>=0)
        val external=inst.addMonitor(viewFilter,null,true)
        val chooser=inst.addMonitor(IntentFilter(Intent.ACTION_CHOOSER),null,true)
        val activities=CopyOnWriteArrayList<String>()
        // Keep account reads local; public catalog and course details use ordinary anonymous transport.
        inst.interceptActivityUsing(object:InterceptingActivityFactory {
            override fun shouldIntercept(cl:ClassLoader,name:String,intent:Intent):Boolean {
                if(name.startsWith(context.packageName+".")) activities.add(name)
                return name==MainActivity::class.java.name
            }
            override fun create(cl:ClassLoader,name:String,intent:Intent):Activity = MainActivity { url ->
                check(url==Student.MINE)
                Jsoup.parse("<h1 id='login-page-title'>Fixture: signed out</h1>",url)
            }
        })
        try {
            ActivityScenario.launch<MainActivity>(start).use { scenario ->
                scenario.onActivity { assertEquals(MainActivity::class.java,it.javaClass) }
                // Indexes are the existing Home guide order, not the order of the live catalog.
                for((index,slug) in listOf(1 to "quran-shikhi",2 to "ummul-muminin-11",0 to "seerah-shikkha")) {
                    val url=Site.CATALOG+"/"+slug
                    val doc=PublicCourseDetails.fetch(url)
                    val title=doc.select("main h1.course-head__title").single().text()
                    val guide="course-"+index
                    ui.onNodeWithTag("home-list").performScrollToNode(hasTestTag(guide))
                    ui.onNodeWithTag(guide).performClick()
                    val last="lesson-"+(courses[index].samples.size-1)
                    ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag(last))
                    val y=ui.onNodeWithTag(last).assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
                    ui.onNode(hasText(button,substring=true) and hasClickAction()).performClick()
                    ui.waitForIdle()
                    assertEquals("Free guide Details requested an HTTP(S) VIEW or chooser instead of navigating natively",0,external.hits+chooser.hits)
                    ui.waitUntil(45000){ui.onAllNodesWithTag("public-course-detail").fetchSemanticsNodes().isNotEmpty()}
                    ui.onNode(hasText(title) and hasAnyAncestor(hasTestTag("public-course-detail"))).assertIsDisplayed()
                    ui.onNodeWithTag("public-course-search").assertDoesNotExist()
                    if(index==2) ui.onNodeWithContentDescription(back).performClick()
                    else inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
                    ui.waitUntil(12000){ui.onAllNodesWithTag(last).fetchSemanticsNodes().isNotEmpty()}
                    val y2=ui.onNodeWithTag(last).assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
                    assertTrue("Guide lost the last visible lesson position: "+y+" -> "+y2,abs(y-y2)<=3f)
                    ui.onNodeWithTag("public-course-detail").assertDoesNotExist()
                    inst.sendStatus(2,Bundle().apply {putString("stream","Guest guide "+slug+" -> exact live title, Back to guide row: "+y+" -> "+y2+" px; no external activity.\n")})
                    ui.onNodeWithContentDescription(back).performClick()
                    ui.onNodeWithTag("home-list").assertExists()
                }
                assertEquals(listOf(MainActivity::class.java.name),activities.toList())
                assertEquals(0,external.hits+chooser.hits)
            }
        } finally {
            inst.useDefaultInterceptingActivityFactory()
            inst.removeMonitor(chooser)
            inst.removeMonitor(external)
        }
    }
}
