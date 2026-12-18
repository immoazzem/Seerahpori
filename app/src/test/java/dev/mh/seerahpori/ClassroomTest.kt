package dev.mh.seerahpori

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
    @Test fun loadsDashboardWithNoLocalFilesAndHandlesFullScreenBack() {
        val controller = launch(Site.DASHBOARD)
        val activity = controller.get()
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val view = requireNotNull(web(activity.window.decorView))
        assertEquals(Site.DASHBOARD,shadowOf(view).lastLoadedUrl)
        assertFalse(view.settings.allowFileAccess)
        assertFalse(view.settings.allowContentAccess)
        assertTrue(view.settings.javaScriptEnabled)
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
        shadowOf(android.os.Looper.getMainLooper()).idle()
        val view = requireNotNull(web(activity.window.decorView))
        assertEquals(sample,shadowOf(view).lastLoadedUrl)
        fun blocked(link: String, top: Boolean) = view.webViewClient.shouldOverrideUrlLoading(view, object : WebResourceRequest {
            override fun getUrl() = Uri.parse(link)
            override fun isForMainFrame() = top
            override fun isRedirect() = false
            override fun hasGesture() = false
            override fun getMethod() = "GET"
            override fun getRequestHeaders() = emptyMap<String, String>()
        })
        assertFalse(blocked(Site.DASHBOARD,true))
        assertFalse(blocked(Site.ROOT + "/login?next=%2Fdashboard",true))
        assertFalse(blocked("https://iframe.mediadelivery.net/",false))
        assertTrue(blocked("https://other.example/",true))
        assertTrue(blocked("file:///local",true))
        assertTrue(blocked("http://www.seerahpori.com",true))
        assertNull(shadowOf(activity).nextStartedActivity)
        controller.close()
    }
}
