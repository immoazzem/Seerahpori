package dev.mh.seerahpori

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Bundle
import android.view.*
import android.webkit.*
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** The official classroom owns authentication and the media player. No JS bridge or injected scripts. */
class ClassroomActivity : ComponentActivity() {
    companion object { const val URL = "dev.mh.seerahpori.page" }
    private lateinit var store: StudyStore
    private var browser by mutableStateOf<WebView?>(null)
    private var location by mutableStateOf(Site.DASHBOARD)
    private var loadPercent by mutableIntStateOf(0)
    private var failure by mutableStateOf<String?>(null)
    private var outside by mutableStateOf<Uri?>(null)
    private var saved by mutableStateOf<Page?>(null)
    private var edit by mutableStateOf<Page?>(null)
    private var fullView: View? = null
    private var fullCallback: WebChromeClient.CustomViewCallback? = null
    private var previousOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    private var validPage = false
    private fun msg(bn: String, en: String) = if (store.english) en else bn

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initial = intent.getStringExtra(URL)
        if (!Site.trusted(initial)) { finish(); return }
        enableEdgeToEdge()
        store = StudyStore(this)
        location = Site.studyLink(savedInstanceState?.getString("study")) ?: initial!!
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { goBack() }
        })
        setContent { StudyTheme(store.english) { Classroom() } }
        startPage()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("study", Site.studyLink(location))
        super.onSaveInstanceState(outState)
    }
    private fun goBack() {
        when {
            fullView != null -> leaveFullscreen()
            browser?.canGoBack() == true -> { failure = null; browser?.goBack() }
            else -> finish()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun startPage() {
        if (!Site.trusted(location)) return
        failure = null
        validPage = false
        loadPercent = 0
        val view = browser ?: WebView(this).also { view ->
            view.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                javaScriptCanOpenWindowsAutomatically = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                mediaPlaybackRequiresUserGesture = true
                safeBrowsingEnabled = true
                setSupportMultipleWindows(false)
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(view, false)
            view.isSaveEnabled = false
            view.webViewClient = SiteClient()
            view.webChromeClient = VideoChrome()
            view.setDownloadListener { _, _, _, _, _ ->
                tip("এই সংস্করণে ফাইল ডাউনলোড করা যায় না।","File downloads aren't supported in this build.")
            }
            browser = view
        }
        view.loadUrl(location)
    }

    private fun tip(bn: String, en: String) {
        Toast.makeText(this, msg(bn,en), Toast.LENGTH_LONG).show()
    }

    private fun updateLocation(url: String?) {
        if (!Site.trusted(url)) return
        location = url!!
        val link = Site.studyLink(url)
        saved = link?.let { store.all().firstOrNull { it.link == link } }
    }

    private inner class SiteClient : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            // Cross-origin video frames must remain subframes. Only Seerahpori may replace the top page.
            if (!request.isForMainFrame) return false
            val uri = request.url
            if (Site.trusted(uri.toString())) return false
            if (uri.host.equals("accounts.google.com", true)) {
                tip("মোবাইল নম্বর বা ইমেইলে কোড নিয়ে লগইন করুন।","Use your phone or email code to sign in here.")
            } else if (request.hasGesture() && uri.scheme == "https" && uri.userInfo == null &&
                !uri.host.isNullOrEmpty() && uri.port in listOf(-1,443)) {
                outside = uri
            } else {
                tip("বাইরের লিংক খোলা যায়নি।","This outside link can’t open here.")
            }
            return true
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            validPage = false
            if (!Site.trusted(url)) {
                view.stopLoading()
                failure = msg("এই লিংকটি সীরাহ পড়ির নয়।","This link is outside Seerahpori.")
                return
            }
            failure = null
            loadPercent = 0
            updateLocation(url)
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
            if (Site.trusted(url)) {
                updateLocation(url)
                if (validPage && failure == null) store.visit(url, view.title)
            }
        }

        override fun onPageFinished(view: WebView, url: String?) {
            if (failure != null || !Site.trusted(url) || view.url != url) return
            updateLocation(url)
            validPage = true
            loadPercent = 100
            store.visit(url, view.title)
            CookieManager.getInstance().flush()
        }
        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) {
                failure = msg("ইন্টারনেট সংযোগ পরীক্ষা করে আবার চেষ্টা করুন।","Check your connection and try again.")
            }
        }
        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
            if (request.isForMainFrame && response.statusCode >= 400) {
                failure = msg("পাতাটি এখন খোলা যাচ্ছে না।","This page is unavailable.") + " (" + response.statusCode + ")"
            }
        }
        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            handler.cancel()
            if (error.url == view.url || error.url == location) {
                failure = msg("নিরাপদ সংযোগ যাচাই করা যায়নি।","The secure connection could not be verified.")
            }
        }
        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            leaveFullscreen()
            if (view === browser) browser = null
            (view.parent as? ViewGroup)?.removeView(view)
            view.destroy()
            failure = msg("পাতাটি বন্ধ হয়ে গেছে। আবার খুলুন।","The page stopped responding. Reopen it to continue.")
            return true
        }
    }

    private inner class VideoChrome : WebChromeClient() {
        override fun onProgressChanged(view: WebView, value: Int) { loadPercent = value }
        override fun onReceivedTitle(view: WebView, title: String?) {
            if (validPage && failure == null && location == view.url) store.visit(location,title)
        }
        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            if (fullView != null) { callback.onCustomViewHidden(); return }
            fullView = view
            fullCallback = callback
            previousOrientation = requestedOrientation
            view.setBackgroundColor(android.graphics.Color.BLACK)
            addContentView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            WindowCompat.getInsetsController(window,window.decorView).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        override fun onHideCustomView() = leaveFullscreen()
    }

    private fun leaveFullscreen() {
        val full = fullView ?: return
        fullView = null
        (full.parent as? ViewGroup)?.removeView(full)
        val callback = fullCallback
        fullCallback = null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window,window.decorView).show(WindowInsetsCompat.Type.systemBars())
        requestedOrientation = previousOrientation
        callback?.onCustomViewHidden()
    }

    override fun onResume() { super.onResume(); browser?.onResume() }
    override fun onPause() {
        browser?.onPause()
        CookieManager.getInstance().flush()
        super.onPause()
    }
    override fun onDestroy() {
        leaveFullscreen()
        browser?.let {
            (it.parent as? ViewGroup)?.removeView(it)
            it.stopLoading()
            it.webChromeClient = null
            it.webViewClient = WebViewClient()
            it.destroy()
        }
        browser = null
        super.onDestroy()
    }

    @Composable
    private fun Classroom() {
        Column(Modifier.fillMaxSize().background(Paper).safeDrawingPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().height(54.dp),verticalAlignment = Alignment.CenterVertically) {
                IconAction(Glyph.BACK,tr("ফিরুন","Back")) { goBack() }
                Mark(Glyph.LOCK,Pine,15)
                Spacer(Modifier.width(6.dp))
                Label(Uri.parse(location).host.orEmpty(),13,FontWeight.SemiBold,Pine,Modifier.weight(1f),1)
                val link = Site.studyLink(location)
                if (link != null && failure == null) {
                    IconAction(Glyph.SAVE,tr("পাঠ ও নোট","Bookmark and notes"),fill = saved != null) {
                        val title = localizedTitle(link,store.english) ?: browser?.title?.takeIf {
                            !it.startsWith("http") && it.isNotBlank()
                        }?.take(120) ?: msg("পাঠ","Lesson")
                        edit = saved ?: Page(link,title)
                    }
                }
                IconAction(Glyph.REFRESH,tr("আবার খুলুন","Refresh")) { startPage() }
                IconAction(Glyph.CLOSE,tr("বন্ধ করুন","Close")) { finish() }
            }
            if (loadPercent < 100 && failure == null) LinearProgressIndicator(
                progress = { loadPercent / 100f }, modifier = Modifier.fillMaxWidth().height(2.dp),color = Pine)
            else HorizontalDivider(color = Line)
            if (Site.login(location) && failure == null) {
                Label(tr("মোবাইল নম্বর বা ইমেইলে কোড নিয়ে লগইন করুন।","Use your phone or email code to sign in here."),13,FontWeight.Medium,
                    MaterialTheme.colorScheme.onPrimaryContainer,Modifier.fillMaxWidth().background(Soft).padding(12.dp))
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                browser?.let { web ->
                    key(web) { AndroidView(factory = { web }, modifier = Modifier.fillMaxSize()) }
                }
                failure?.let { reason ->
                    Surface(Modifier.fillMaxSize(),color = Backdrop) {
                        Column(Modifier.fillMaxSize().padding(26.dp),verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Label(tr("ক্লাসরুম খোলা যায়নি","Couldn’t open the classroom"),20,FontWeight.Bold)
                            Spacer(Modifier.height(7.dp))
                            Label(reason,15,color = Muted)
                            Spacer(Modifier.height(22.dp))
                            Action(tr("আবার চেষ্টা করুন","Try again")) { startPage() }
                            TextButton(onClick = { location = Site.DASHBOARD; startPage() }) {
                                Label(tr("ড্যাশবোর্ড","Dashboard"),15,FontWeight.SemiBold,Pine)
                            }
                        }
                    }
                }
            }
        }
        edit?.let { page ->
            EditPage(page,saved != null,{ edit = null }) { item, remove ->
                if (remove) store.remove(item.link) else store.save(item)
                saved = store.all().find { it.link == Site.studyLink(location) }
                edit = null
            }
        }
        outside?.let { uri ->
            AlertDialog(onDismissRequest = { outside = null },containerColor = Paper,
                title = { Label(tr("অন্য অ্যাপে খুলবেন?","Open outside the app?"),19,FontWeight.Bold) },
                text = { Label(uri.host.orEmpty()) },
                confirmButton = { TextButton(onClick = {
                    outside = null
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW,uri).addCategory(Intent.CATEGORY_BROWSABLE)) }
                        .onFailure { tip("লিংকটি খোলা যায়নি।","Couldn’t open the link.") }
                }) { Label(tr("খুলুন","Open"),15,FontWeight.Bold,Pine) } },
                dismissButton = { TextButton(onClick = { outside = null }) { Label(tr("বাতিল","Cancel")) } })
        }
    }
}
