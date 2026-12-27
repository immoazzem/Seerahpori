package dev.mh.seerahpori

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.webkit.CookieManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.MonitoringInstrumentation
import androidx.test.runner.intercepting.InterceptingActivityFactory
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * One package-launcher journey. Enrollment input alone is supplied locally to the two
 * Android-created MainActivities; the public course, catalog, refund policy and all Back,
 * bookmark, state-restoration and on-device storage paths are the production implementation.
 * Uses a throwaway, known 0.4.0 upgrade seed. No credentials or real enrolled user.
 */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
@Suppress("DEPRECATION")
class IntegratedGuideShelfDeviceTest {
    @get:Rule val ui=createEmptyComposeRule()

    @Test fun publicCourseReturnsToItsGuideAndTheDraftSurvivesAChangeInEnrollmentState() {
        val inst=InstrumentationRegistry.getInstrumentation() as MonitoringInstrumentation
        val ctx=inst.targetContext
        val store=StudyStore(ctx)
        val seed=Page(Site.ROOT+"/learn/example-course/example-class","Study sample","পড়া চালিয়ে যাব")
        val course=courses.single { it.slug=="ummul-muminin-11" }
        val sample=course.samples.first()
        val saved=Page(course.preview(sample),"Guide note after reading the refund policy","My own local note\nশুধু এই ফোনে")
        val seededPreview=courses.first().let { it.preview(it.samples.first()) }
        assertTrue(store.english)
        assertEquals(listOf(seed),store.all())
        assertEquals(seed.copy(note=""),store.recent)
        assertEquals(47,store.position(seededPreview))
        fun assertNoSession() {
            var noSession=false
            inst.runOnMainSync { noSession=CookieManager.getInstance().getCookie(Site.DASHBOARD).isNullOrBlank() }
            assertTrue("Disposable emulator must not have site credentials",noSession)
        }
        assertNoSession()
        val start=ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)!!
        assertEquals(Intent.ACTION_MAIN,start.action)
        assertTrue(Intent.CATEGORY_LAUNCHER in start.categories.orEmpty())
        assertEquals(MainActivity::class.java.name,start.component?.className)
        val view=IntentFilter(Intent.ACTION_VIEW).apply {
            addDataScheme("http");addDataScheme("https")
            addCategory(Intent.CATEGORY_DEFAULT);addCategory(Intent.CATEGORY_BROWSABLE)
        }
        assertTrue(view.match(ctx.contentResolver,Intent(Intent.ACTION_VIEW,Uri.parse(course.url)),false,"IntegratedGuide")>=0)
        val guards=listOf(inst.addMonitor(view,null,true),inst.addMonitor(IntentFilter(Intent.ACTION_CHOOSER),null,true),
            inst.addMonitor(LoginActivity::class.java.name,null,true),inst.addMonitor(ClassroomActivity::class.java.name,null,true))
        val born=AtomicInteger()
        val opened=CopyOnWriteArrayList<String>()
        val reads=CopyOnWriteArrayList<Pair<Int,String>>()
        inst.interceptActivityUsing(object:InterceptingActivityFactory {
            override fun shouldIntercept(cl:ClassLoader,name:String,intent:Intent):Boolean {
                if(name.startsWith(ctx.packageName+".")) opened.add(name)
                return name==MainActivity::class.java.name
            }
            override fun create(cl:ClassLoader,name:String,intent:Intent):Activity {
                val generation=born.incrementAndGet()
                check(generation in 1..2)
                return MainActivity { route ->
                    reads.add(generation to route)
                    check(route==Student.MINE)
                    val html=if(generation==1) ProgressFixture.html()
                        else "<h1 id='login-page-title'>Local signed-out fixture</h1>"
                    EnrollmentHomeFixture.doc(html,route)
                }
            }
        })
        fun tag(name:String)=ui.onNodeWithTag(name)
        fun awaitTag(name:String)=ui.waitUntil(45000){ui.onAllNodesWithTag(name).fetchSemanticsNodes().isNotEmpty()}
        fun back()=inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        fun report(message:String)=inst.sendStatus(2,Bundle().apply {putString("stream",message+"\n")})
        val home=tag("home-list")
        val unknown=hasTestTag("enrolled-course") and hasText(ProgressFixture.inconsistent)
        val editorTitle=ui.onNode(hasSetTextAction() and !hasTestTag("notes"))
        try {
            ActivityScenario.launch<MainActivity>(start).use { scenario ->
                scenario.onActivity { assertEquals(MainActivity::class.java,it.javaClass) }
                ui.waitUntil(20000){ui.onAllNodesWithText("See all").fetchSemanticsNodes().isNotEmpty()}
                home.performScrollToNode(unknown)
                ui.onNode(unknown).assert(hasText("Progress unavailable"))
                home.performScrollToNode(hasText("See all"))
                ui.onNodeWithText("See all").performClick()
                ui.onNodeWithText("All · 5").assertExists()
                ui.onNodeWithText("Ongoing · 2").assertExists()
                ui.onNodeWithText("Completed · 1").performClick()
                val done=hasTestTag("enrolled-course") and hasText(ProgressFixture.finished)
                tag("course-list").performScrollToNode(done)
                ui.onNode(done).assert(hasText("8/8 lessons completed"))
                back()
                awaitTag("home-list")
                report("First MainActivity: five invented enrollments (2 ongoing, 1 completed); inconsistent progress not shown as complete.")

                val guide="course-"+courses.indexOf(course)
                home.performScrollToNode(hasTestTag(guide)); tag(guide).performClick()
                val last="lesson-"+course.samples.lastIndex
                ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag(last))
                val guideY=tag(last).assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
                // Independently identify what the live ordinary course actually advertises.
                val page=PublicCourseDetails.fetch(course.url)
                val title=page.select("main h1.course-head__title").single().text()
                assertTrue(page.select("footer a[href]").any { it.absUrl("href")==Site.REFUND && it.ownText()=="রিফান্ড পলিসি" })
                val policy=PublicServices.fetch(Site.REFUND)
                val heading=policy.select("main.legal article.legal__doc h1").single().text()
                val section=policy.select("main.legal article.legal__doc .legal__section > h2")[1].text()
                ui.onNode(hasText("Details",substring=true) and hasClickAction()).performClick()
                awaitTag("public-course-detail")
                ui.onNode(hasText(title) and hasAnyAncestor(hasTestTag("public-course-detail"))).assertIsDisplayed()
                tag("public-course-detail").performScrollToNode(hasTestTag("course-refund-policy"))
                val feeY=tag("course-refund-policy").assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
                tag("course-refund-policy").performClick()
                awaitTag("public-policy")
                tag("policy-tab-refund").assertIsSelected()
                ui.onNode(hasText(heading) and hasAnyAncestor(hasTestTag("public-policy"))).assertIsDisplayed()
                tag("public-policy").performScrollToNode(hasText(section))
                ui.onNodeWithText(section).assertIsDisplayed()
                back(); awaitTag("public-course-detail")
                val feeBack=tag("course-refund-policy").assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
                assertTrue("Refund Back lost course fee position: "+feeY+" -> "+feeBack,abs(feeY-feeBack)<=3f)
                back(); awaitTag(last)
                val guideBack=tag(last).assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
                assertTrue("Course Back lost original guide position: "+guideY+" -> "+guideBack,abs(guideY-guideBack)<=3f)
                tag("public-course-search").assertDoesNotExist()
                tag("public-course-detail").assertDoesNotExist()
                report("Live anonymous Ummul Muminin guide → course → refund rules → course fee "+feeY+" / "+feeBack+" px → original guide row "+guideY+" / "+guideBack+" px.")

                ui.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
                ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("lesson-0"))
                ui.onAllNodesWithContentDescription("Save").onFirst().performClick()
                editorTitle.assertTextEquals(sample.en).performTextReplacement(saved.title)
                tag("notes").performTextReplacement(saved.note)
                assertEquals("Typing cannot persist a local note",listOf(seed),store.all())
                var first:MainActivity?=null
                scenario.onActivity { first=it }
                scenario.recreate()
                scenario.onActivity { assertNotSame(first,it) }
                awaitTag("notes")
                editorTitle.assertTextEquals(saved.title)
                tag("notes").assertTextEquals(saved.note)
                assertEquals("Restoring a draft cannot save it",listOf(seed),store.all())
                ui.onNode(hasText("Save") and hasClickAction()).performClick()
                assertEquals(listOf(saved,seed),store.all())
                ui.onNodeWithContentDescription("Back").performClick()
                awaitTag("home-list"); home.performScrollToIndex(0)
                awaitTag("my-courses")
                ui.onNode(hasTestTag("my-courses") and hasClickAction()).assertIsDisplayed()
                ui.onNodeWithText("Sign in").assertExists()
                tag("enrolled-course").assertDoesNotExist()
                ui.onNodeWithText("See all").assertDoesNotExist()
                ui.onNodeWithText("Saved").performClick()
                ui.onNodeWithText(saved.title).assertIsDisplayed()
                ui.onNodeWithText(saved.note).assertExists()
                ui.onNodeWithText(seed.title).assertExists()
                assertEquals(listOf(saved,seed),store.all())
                assertEquals(seed.copy(note=""),store.recent)
                assertEquals(47,store.position(seededPreview))
                assertNoSession()
                assertEquals(listOf(1 to Student.MINE,2 to Student.MINE),reads.toList())
                assertEquals(listOf(MainActivity::class.java.name,MainActivity::class.java.name),opened.toList())
                assertEquals(0,guards.sumOf { it.hits })
                report("Second MainActivity: exact unsaved draft survived; only explicit Save wrote the selected public lesson. Guest Home dropped all invented progress; Saved retained the new note and 0.4.0 seed; original history/time unchanged. Two local enrollment reads; no login, lesson or external handoff.")
            }
        } finally {
            inst.useDefaultInterceptingActivityFactory()
            guards.forEach(inst::removeMonitor)
            // Remove only this test's exact invented record; never erase the shelf.
            if(saved in store.all()) store.remove(saved.link)
            if(store.all()==listOf(seed)) {
                val prefs=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
                assertTrue(prefs.edit().putBoolean("integratedGuideFixtureFlushed",true).commit())
            }
        }
    }
}
