package dev.mh.seerahpori

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.webkit.CookieManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.MonitoringInstrumentation
import androidx.test.runner.intercepting.InterceptingActivityFactory
import java.util.concurrent.CopyOnWriteArrayList
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Runs only against the known synthetic bookmark seeded by the disposable 0.4 upgrade gate.
 * Ordinary launcher, production prefs, editor and Activity recreation. No lesson or account page is opened. */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
@Suppress("DEPRECATION")
class BookmarkDraftLauncherDeviceTest {
    @get:Rule val ui=createEmptyComposeRule()
    private val original=Page(Site.ROOT+"/learn/example-course/example-class","Study sample","পড়া চালিয়ে যাব")
    private val inst get()=InstrumentationRegistry.getInstrumentation() as MonitoringInstrumentation
    private val store get()=StudyStore(inst.targetContext)
    private fun report(message:String)=inst.sendStatus(2,Bundle().apply {putString("stream",message+"\n")})
    private fun title()=ui.onNode(hasSetTextAction() and !hasTestTag("notes"))
    private fun note()=ui.onNodeWithTag("notes")
    private fun flushCleanSeed() {
        assertEquals("Cleanup may only flush the disposable original",listOf(original),store.all())
        // runCheck starts a separate instrumentation process for each method. A synchronous
        // marker, as in UpgradeDeviceTest, drains earlier SharedPreferences.apply() writes.
        val prefs=inst.targetContext.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        assertTrue(prefs.edit().putLong("bookmarkDraftFixtureFlush",System.nanoTime()).commit())
    }


    private fun withLauncher(body:(ActivityScenario<MainActivity>)->Unit) {
        val ctx=inst.targetContext
        val start=ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)!!
        assertEquals(Intent.ACTION_MAIN,start.action)
        assertTrue(start.categories.orEmpty().contains(Intent.CATEGORY_LAUNCHER))
        assertEquals(MainActivity::class.java.name,start.component?.className)
        assertEquals("Disposable upgrade seed required",listOf(original),store.all())
        assertTrue("English is part of the known upgrade seed",store.english)
        var noCookie=false
        inst.runOnMainSync { noCookie=CookieManager.getInstance().getCookie(Site.DASHBOARD).isNullOrBlank() }
        assertTrue("No real account session permitted",noCookie)
        val view=IntentFilter(Intent.ACTION_VIEW).apply {
            addDataScheme("http"); addDataScheme("https")
            addCategory(Intent.CATEGORY_DEFAULT); addCategory(Intent.CATEGORY_BROWSABLE)
        }
        assertTrue(view.match(ctx.contentResolver,Intent(Intent.ACTION_VIEW,android.net.Uri.parse(Site.CATALOG)),false,"BookmarkDraft")>=0)
        val monitors=listOf(inst.addMonitor(view,null,true),inst.addMonitor(IntentFilter(Intent.ACTION_CHOOSER),null,true),
            inst.addMonitor(LoginActivity::class.java.name,null,true),inst.addMonitor(ClassroomActivity::class.java.name,null,true))
        val routes=CopyOnWriteArrayList<String>()
        val activities=CopyOnWriteArrayList<String>()
        inst.interceptActivityUsing(object:InterceptingActivityFactory {
            override fun shouldIntercept(cl:ClassLoader,name:String,intent:Intent):Boolean {
                if(name.startsWith(ctx.packageName+".")) activities.add(name)
                return name==MainActivity::class.java.name
            }
            override fun create(cl:ClassLoader,name:String,intent:Intent):Activity=MainActivity { route ->
                routes.add(route); check(route==Student.MINE)
                Jsoup.parse("<h1 id='login-page-title'>Synthetic signed out</h1>",route)
            }
        })
        try {
            ActivityScenario.launch<MainActivity>(start).use { scenario ->
                body(scenario)
                assertTrue(routes.size>=2 && routes.all { it==Student.MINE })
                assertEquals(listOf(MainActivity::class.java.name,MainActivity::class.java.name),activities.toList())
                assertTrue(monitors.all { it.hits==0 })
            }
        } finally {
            inst.useDefaultInterceptingActivityFactory()
            monitors.forEach(inst::removeMonitor)
        }
    }

    private fun recreate(scenario:ActivityScenario<MainActivity>,expectedTitle:String,expectedNote:String) {
        title().assertTextEquals(expectedTitle)
        note().assertTextEquals(expectedNote)
        assertEquals("Typing must not auto-save",listOf(original),store.all())
        var before:MainActivity?=null
        scenario.onActivity { before=it }
        scenario.recreate()
        scenario.onActivity { assertNotSame("Android must create a different Activity",before,it) }
        ui.waitForIdle()
        assertEquals("Recreation must not change disk",listOf(original),store.all())
        val visible=ui.onAllNodesWithTag("notes").fetchSemanticsNodes().size
        report("New Activity; editor count="+visible+"; committed local bookmarks unchanged.")
        assertEquals("Android recreated MainActivity but the open bookmark editor and unsaved draft disappeared",1,visible)
        title().assertTextEquals(expectedTitle)
        note().assertTextEquals(expectedNote)
    }

    @Test fun newGuideBookmarkDraftSurvivesRecreationUntilExplicitSave() {
        val course=courses.first()
        val link=course.preview(course.samples.first())
        val item=Page(link,"Draft title A","First observation\nদ্বিতীয় লাইন")
        try {
            withLauncher { scenario ->
                ui.onNodeWithTag("home-list").performScrollToNode(hasTestTag("course-0"))
                ui.onNodeWithTag("course-0").performClick()
                ui.onNodeWithTag("lesson-0").assertExists()
                ui.onAllNodesWithContentDescription("Save").onFirst().performClick()
                title().assertTextEquals(course.samples.first().en)
                title().performTextReplacement(item.title)
                note().performTextReplacement(item.note)
                recreate(scenario,item.title,item.note)
                ui.onNode(hasText("Save") and hasClickAction()).performClick()
                assertEquals(listOf(item,original),store.all())
                ui.onNodeWithContentDescription("Back").performClick()
                ui.onNodeWithText("Saved").performClick()
                ui.onNodeWithText(item.title).assertIsDisplayed()
                ui.onNodeWithText(item.note).assertExists()
                report("New guide draft: title and multiline note survived; explicit Save wrote only the selected public lesson; original preserved.")
            }
        } finally {
            // Remove only our invented record, never anything else.
            if(item in store.all()) store.remove(item.link)
            if(store.all()==listOf(original)) flushCleanSeed()
        }
    }

    @Test fun savedNoteEditSurvivesRecreationAndCancelKeepsOriginal() {
        val editedTitle="Uncommitted title B"
        val editedNote="Discard these local words\nএই অংশটিও বাতিল"
        withLauncher { scenario ->
            ui.onNodeWithText("Saved").performClick()
            ui.onNodeWithText(original.title).assertIsDisplayed()
            ui.onNodeWithContentDescription("Edit note").performClick()
            title().assertTextEquals(original.title)
            note().assertTextEquals(original.note)
            title().performTextReplacement(editedTitle)
            note().performTextReplacement(editedNote)
            recreate(scenario,editedTitle,editedNote)
            ui.onNodeWithContentDescription("Cancel").performClick()
            note().assertDoesNotExist()
            assertEquals(listOf(original),store.all())
            ui.onNodeWithText(original.note).assertExists()
            ui.onNodeWithContentDescription("Edit note").performClick()
            title().assertTextEquals(original.title)
            note().assertTextEquals(original.note)
            report("Saved-tab draft: title and multiline note survived; Cancel plus reopen showed only the original, not the discarded draft.")
        }
    }

    @Test fun removedSavedPublicBookmarkIsNotRestoredAsANewDraft() {
        val course=courses.first()
        val link=course.preview(course.samples.first())
        val savedPublic=Page(link,"Temporary public bookmark","Fixture starting text")
        val readded=Page(link,"Re-added public bookmark","Independent replacement text")
        try {
            withLauncher { scenario ->
                ui.onNodeWithText("Saved").performClick()
                // A second local view may save/remove bookmarks while this Activity is stopped.
                scenario.moveToState(Lifecycle.State.CREATED)
                store.save(savedPublic)
                scenario.moveToState(Lifecycle.State.RESUMED)
                ui.onNodeWithText(savedPublic.title).assertExists()
                ui.onAllNodesWithContentDescription("Edit note").onFirst().performClick()
                title().assertTextEquals(savedPublic.title)
                note().performTextReplacement("Do not resurrect these words")
                scenario.moveToState(Lifecycle.State.CREATED)
                store.remove(link)
                scenario.recreate()
                scenario.moveToState(Lifecycle.State.RESUMED)
                ui.waitForIdle()
                assertEquals(listOf(original),store.all())
                val count=ui.onAllNodesWithTag("notes").fetchSemanticsNodes().size
                report("Previously saved public entry no longer exists; editor count="+count+"; original seed intact.")
                assertEquals("Missing saved bookmark incorrectly restored as a new public bookmark draft",0,count)
                // Reappearance of the same URL is not authorization to reopen an abandoned draft.
                scenario.moveToState(Lifecycle.State.CREATED)
                store.save(readded)
                scenario.moveToState(Lifecycle.State.RESUMED)
                ui.onNodeWithText(readded.title).assertExists()
                note().assertDoesNotExist()
                ui.onAllNodesWithContentDescription("Edit note").onFirst().performClick()
                title().assertTextEquals(readded.title)
                note().assertTextEquals(readded.note)
                ui.onNodeWithContentDescription("Cancel").performClick()
                assertEquals(listOf(readded,original),store.all())
                report("Removed record stayed absent; the same URL re-added locally stayed closed until tapped and opened only its new text.")
            }
        } finally {
            if(store.all().any { it==savedPublic || it==readded }) store.remove(link)
            if(store.all()==listOf(original)) flushCleanSeed()
        }
    }
}
