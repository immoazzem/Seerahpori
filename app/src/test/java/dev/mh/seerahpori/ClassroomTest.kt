package dev.mh.seerahpori

import androidx.compose.ui.test.junit4.createEmptyComposeRule
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ClassroomTest {
    @get:Rule val compose=createEmptyComposeRule()
    private fun coursePlayer(activity:ClassroomActivity):WebView {
        compose.waitForIdle()
        compose.runOnIdle { activity.useCoursePlayer() }
        compose.waitForIdle()
        return requireNotNull(web(activity.window.decorView))
    }
    private fun launch(url: String) = Robolectric.buildActivity(ClassroomActivity::class.java,
        Intent(RuntimeEnvironment.getApplication(), ClassroomActivity::class.java).putExtra(ClassroomActivity.URL,url))
        .setup()
    private fun web(view: View): WebView? {
        if (view is WebView) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) web(view.getChildAt(i))?.let { return it }
        return null
    }
    @Test fun refusesAnExternalStart() {
        val activity = launch("https://example.org/dashboard")
        assertTrue(activity.get().isFinishing)
        activity.close()
    }
    @Test fun loadsMediaWithNoLocalFilesAndHandlesFullScreenBack() {
        val route=courses.first().let { it.preview(it.samples.first()) }
        val controller = launch(route)
        val activity = controller.get()
        val view = coursePlayer(activity)
        assertEquals(route,shadowOf(view).lastLoadedUrl)
        assertFalse(view.settings.allowFileAccess)
        assertFalse(view.settings.allowContentAccess)
        assertTrue(view.settings.javaScriptEnabled)
        assertFalse(view.settings.mediaPlaybackRequiresUserGesture)
        assertEquals(1f,view.alpha)
        view.webViewClient.onPageStarted(view,route,null)
        val orientation = activity.requestedOrientation
        var hidden = false
        val movie = View(activity)
        view.webChromeClient!!.onShowCustomView(movie) { hidden = true }
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, activity.requestedOrientation)
        assertNotNull(movie.parent)
        activity.onBackPressedDispatcher.onBackPressed()
        assertTrue(hidden)
        assertNull(movie.parent)
        assertEquals(orientation, activity.requestedOrientation)
        assertFalse(activity.isFinishing)
        controller.close()
    }
    @Test fun lessonLinkStaysInTheClassroomAndOutsideTopLevelIsBlocked() {
        val first = courses.first()
        val sample = first.preview(first.samples.first())
        val controller = launch(sample)
        val activity = controller.get()
        val view = coursePlayer(activity)
        assertEquals(sample,shadowOf(view).lastLoadedUrl)
        fun blocked(link: String, top: Boolean) = view.webViewClient.shouldOverrideUrlLoading(view, object : WebResourceRequest {
            override fun getUrl() = Uri.parse(link)
            override fun isForMainFrame() = top
            override fun isRedirect() = false
            override fun hasGesture() = false
            override fun getMethod() = "GET"
            override fun getRequestHeaders() = emptyMap<String, String>()
        })
        assertTrue(blocked(Site.DASHBOARD,true))
        assertFalse(blocked(sample,true))
        assertTrue(blocked(Site.ROOT + "/login?next=%2Fdashboard",true))
        assertFalse(blocked("https://iframe.mediadelivery.net/",false))
        assertTrue(blocked("https://other.example/",true))
        assertTrue(blocked("file:///local",true))
        assertTrue(blocked("http://www.seerahpori.com",true))
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.close()
    }

    @Test fun noWebDashboardOrCatalog() {
        listOf(Site.DASHBOARD,Student.MINE,Site.CATALOG,Site.ROOT,Student.LOGIN).forEach { url ->
            val test=launch(url)
            assertTrue(test.get().isFinishing)
            test.close()
        }
    }
    @Test fun loginClosesOnStudentRedirect() {
        val owner=Robolectric.buildActivity(LoginActivity::class.java).setup()
        val a=owner.get()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val form=requireNotNull(web(a.window.decorView))
        assertEquals(Student.LOGIN,shadowOf(form).lastLoadedUrl)
        assertTrue(form.settings.mediaPlaybackRequiresUserGesture)
        assertFalse(a.isFinishing)
        form.webViewClient.doUpdateVisitedHistory(form,Student.MINE,false)
        assertTrue(a.isFinishing)
        assertEquals(android.app.Activity.RESULT_OK,shadowOf(a).resultCode)
        owner.close()
    }
}
