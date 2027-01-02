package dev.mh.seerahpori

import android.app.Activity
import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.webkit.CookieManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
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

/** The real MainActivity editor with a synthetic malformed shelf. The only allowed
 * installation is a fresh disposable debug emulator with NO account or existing shelf. */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
@Suppress("DEPRECATION")
class BookmarkRefusalDeviceTest {
    @get:Rule val ui=createEmptyComposeRule()

    @Test fun malformedShelfRefusalRetainsDraftAndSurfacesNotice() {
        val args=InstrumentationRegistry.getArguments()
        assertEquals("YES",args.getString("qaDisposable"))
        val id=requireNotNull(args.getString("qaId"))
        check(id.matches(Regex("[0-9a-f]{12}")))
        check(android.os.Build.FINGERPRINT.startsWith("generic") ||
            android.os.Build.MODEL.contains("sdk_gphone",ignoreCase=true))
        check(Looper.myLooper()!=Looper.getMainLooper())
        val inst=InstrumentationRegistry.getInstrumentation() as MonitoringInstrumentation
        val ctx=inst.targetContext
        assertEquals("dev.mh.seerahpori",ctx.packageName)
        val prefs=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        assertTrue("Fresh isolated test installation required; never overwrite an existing shelf",prefs.all.isEmpty())
        assertTrue("Fresh isolated bookmark namespace required",ctx.getSharedPreferences("bookmarks-v1",Context.MODE_PRIVATE).all.isEmpty())
        var noCookie=false
        inst.runOnMainSync { noCookie=CookieManager.getInstance().getCookie(Site.DASHBOARD).isNullOrBlank() }
        assertTrue("No actual account permitted",noCookie)
        val fixture="[{synthetic malformed shelf; preserve these exact bytes"
        assertTrue(prefs.edit().putString("qaBookmarkRefusalFixture",id).putString("saved",fixture)
            .putBoolean("english",true).commit())
        val start=requireNotNull(ctx.packageManager.getLaunchIntentForPackage(ctx.packageName))
        assertEquals(MainActivity::class.java.name,start.component?.className)
        val opened=CopyOnWriteArrayList<String>()
        val routes=CopyOnWriteArrayList<String>()
        val view=IntentFilter(Intent.ACTION_VIEW).apply {
            addDataScheme("http");addDataScheme("https");addCategory(Intent.CATEGORY_DEFAULT)
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val monitors=listOf(inst.addMonitor(view,null,true),inst.addMonitor(IntentFilter(Intent.ACTION_CHOOSER),null,true),
            inst.addMonitor(LoginActivity::class.java.name,null,true),inst.addMonitor(ClassroomActivity::class.java.name,null,true))
        inst.interceptActivityUsing(object:InterceptingActivityFactory {
            override fun shouldIntercept(cl:ClassLoader,name:String,intent:Intent):Boolean {
                if(name.startsWith(ctx.packageName+".")) opened.add(name)
                return name==MainActivity::class.java.name
            }
            override fun create(cl:ClassLoader,name:String,intent:Intent):Activity=MainActivity { route ->
                routes.add(route);check(route==Student.MINE)
                Jsoup.parse("<h1 id='login-page-title'>Synthetic signed out</h1>",route)
            }
        })
        try {
            ActivityScenario.launch<MainActivity>(start).use {
                ui.onNodeWithTag("home-list").performScrollToNode(hasTestTag("course-0"))
                ui.onNodeWithTag("course-0").performClick()
                ui.onNodeWithTag("lesson-0").assertExists()
                ui.onAllNodesWithContentDescription("Save").onFirst().performClick()
                val title=ui.onNode(hasSetTextAction() and !hasTestTag("notes"))
                val note=ui.onNodeWithTag("notes")
                val proposedTitle="Do not lose this draft"
                val proposedNote="Uncommitted draft\nবাংলা নোট"
                title.performTextReplacement(proposedTitle)
                note.performTextReplacement(proposedNote)
                val notice="Saved notes could not be safely changed. Previous confirmed data is retained."
                // Compose can prove the visible editor; a Toast belongs to another
                // UI surface. Require its exact accessibility announcement separately.
                val event=runCatching {
                    inst.uiAutomation.executeAndWaitForEvent(
                        Runnable { ui.onNode(hasText("Save") and hasClickAction()).performClick() },
                        UiAutomation.AccessibilityEventFilter { e ->
                            e.eventType==AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED &&
                                e.text.any { it.toString()==notice }
                        },5000L)
                }
                ui.waitForIdle()
                title.assertIsDisplayed().assertTextEquals(proposedTitle)
                note.assertExists().assertTextEquals(proposedNote)
                assertEquals("Do not overwrite the unreadable root",fixture,prefs.getString("saved",null))
                // No event means the notification surface remains unverified; don't
                // treat a preserved draft alone as positive toast evidence.
                val observed=event.getOrThrow()
                observed.recycle()
                ui.onNodeWithContentDescription("Cancel").performClick()
                note.assertDoesNotExist()
                assertEquals(fixture,prefs.getString("saved",null))
                assertTrue(routes.isNotEmpty() && routes.all { it==Student.MINE })
                assertEquals(listOf(MainActivity::class.java.name),opened.toList())
                assertTrue(monitors.all { it.hits==0 })
            }
        } finally {
            inst.useDefaultInterceptingActivityFactory()
            monitors.forEach(inst::removeMonitor)
            // Only our three explicitly seeded keys, and only with our marker.
            if(prefs.getString("qaBookmarkRefusalFixture",null)==id) {
                assertTrue(prefs.edit().remove("qaBookmarkRefusalFixture").remove("saved").remove("english").commit())
            }
        }
    }
}
