package dev.mh.seerahpori

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Bundle
import android.webkit.*
import android.widget.Toast
import androidx.activity.ComponentActivity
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

@SuppressLint("SetJavaScriptEnabled")
internal fun WebView.configureForStudy() {
    settings.apply {
        javaScriptEnabled=true
        domStorageEnabled=true
        allowFileAccess=false
        allowContentAccess=false
        javaScriptCanOpenWindowsAutomatically=false
        mixedContentMode=WebSettings.MIXED_CONTENT_NEVER_ALLOW
        mediaPlaybackRequiresUserGesture=true
        safeBrowsingEnabled=true
        setSupportMultipleWindows(false)
    }
    CookieManager.getInstance().setAcceptCookie(true)
    CookieManager.getInstance().setAcceptThirdPartyCookies(this,false)
    isSaveEnabled=false
}

class LoginActivity : ComponentActivity() {
    private lateinit var form:WebView
    private var failed by mutableStateOf(false)
    private var completed by mutableStateOf(false)
    private fun complete() {
        if(completed) return
        completed=true
        form.visibility=android.view.View.INVISIBLE
        CookieManager.getInstance().flush()
        setResult(RESULT_OK)
        finish()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Reauthentication can select a different learner. Old classroom callbacks have an older ticket.
        val store=StudyStore(this)
        store.resetPrivateHistory()
        val english=store.english
        form=WebView(this).apply {
            configureForStudy()
            webViewClient=object:WebViewClient() {
                override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest):Boolean {
                    if(!request.isForMainFrame) return false
                    val dest=request.url.toString()
                    if(Student.isLibrary(dest)) { complete(); return true }
                    if(Site.login(dest)) return false
                    Toast.makeText(this@LoginActivity,if(english) "Use your mobile or email code." else
                        "মোবাইল নম্বর বা ইমেইলের কোড ব্যবহার করুন।",Toast.LENGTH_SHORT).show()
                    return true
                }
                private fun arrived(view:WebView,dest:String?) {
                    if(Student.isLibrary(dest)) complete()
                    else if(!Site.login(dest) && dest!="about:blank") { view.stopLoading(); failed=true }
                }
                override fun doUpdateVisitedHistory(view:WebView,url:String?,isReload:Boolean)=arrived(view,url)
                override fun onPageStarted(view:WebView,url:String?,favicon:Bitmap?)=arrived(view,url)
                override fun onPageFinished(view:WebView,url:String?) { if(Student.isLibrary(url)) complete() }
                override fun onReceivedError(view:WebView,request:WebResourceRequest,error:WebResourceError) {
                    if(request.isForMainFrame && !completed) failed=true
                }
            }
        }
        setContent { StudyTheme(english) {
            Column(Modifier.fillMaxSize().background(Paper).safeDrawingPadding().imePadding()) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    IconAction(Glyph.CLOSE,tr("বন্ধ করুন","Close")) { finish() }
                    Mark(Glyph.LOCK,Pine,17)
                    Label("www.seerahpori.com",14,FontWeight.SemiBold,Pine,Modifier.padding(8.dp))
                }
                Label(tr("মোবাইল নম্বর বা ইমেইল দিয়ে লগইন করুন।","Sign in using your phone or email code."),14,
                    modifier=Modifier.fillMaxWidth().background(Soft).padding(14.dp))
                if(failed) Action(tr("আবার চেষ্টা করুন","Try again"),Modifier.padding(16.dp)) {
                    failed=false;form.loadUrl(Student.LOGIN)
                } else if(!completed) AndroidView({form},Modifier.fillMaxSize())
            }
        } }
        form.loadUrl(Student.LOGIN)
    }
    override fun onDestroy() {
        (form.parent as? android.view.ViewGroup)?.removeView(form)
        form.stopLoading()
        form.destroy()
        super.onDestroy()
    }
}
