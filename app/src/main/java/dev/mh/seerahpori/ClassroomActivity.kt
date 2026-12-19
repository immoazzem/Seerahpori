package dev.mh.seerahpori

import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import android.view.*
import android.webkit.*
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import kotlin.coroutines.resume
import org.json.JSONTokener
import org.jsoup.Jsoup

/** Native classroom. Only the provider's video rectangle is ever exposed by the media surface. */
class ClassroomActivity : ComponentActivity() {
    companion object { const val URL="dev.mh.seerahpori.page" }
    private lateinit var store:StudyStore
    private var selected by mutableStateOf("")
    private var panel by mutableStateOf(Panel.Loading)
    private var syllabus by mutableStateOf<Syllabus?>(null)
    private var listError by mutableStateOf(false)
    private var player by mutableStateOf<WebView?>(null)
    private var playback by mutableStateOf(Playback())
    private var resumeAt by mutableIntStateOf(0)
    private var saved by mutableStateOf<Page?>(null)
    private var fullView:View?=null
    private var fullCallback:WebChromeClient.CustomViewCallback?=null
    private var previousOrientation=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    private val mediaScript by lazy { assets.open("media-panel.js").bufferedReader().use { it.readText() } }
    private var loadJob:Job?=null
    private var observe:Job?=null
    private var serial=0
    private var monitor=VideoState()
    private val login=registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if(it.resultCode==RESULT_OK) { syllabus=null; select(selected) }
    }

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val initial=savedInstanceState?.getString("lesson") ?: intent.getStringExtra(URL)
        if(initial==null || !Student.isMedia(initial)) { finish();return }
        enableEdgeToEdge()
        store=StudyStore(this)
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if(fullView!=null) leaveFullscreen() else finish()
            }
        })
        select(initial)
        setContent { StudyTheme(store.english) {
            LessonScreen(selected,syllabus,listError,player,panel,playback,resumeAt,saved,
                { if(fullView!=null) leaveFullscreen() else finish() },::select,
                { if(panel==Panel.Login) login.launch(Intent(this,LoginActivity::class.java)) else select(selected) },
                ::command,{ item,remove ->
                    if(remove) store.remove(item.link) else store.save(item)
                    saved=store.all().find { it.link==selected }
                })
        } }
    }
    override fun onSaveInstanceState(outState:Bundle) {
        outState.putString("lesson",selected)
        super.onSaveInstanceState(outState)
    }
    private fun select(link:String) {
        if(!Student.isMedia(link) || (selected.isNotEmpty() && Student.slug(link)!=Student.slug(selected))) return
        rememberPosition()
        leaveFullscreen()
        serial++
        val round=serial
        val retry=selected==link
        monitor=VideoState()
        loadJob?.cancel()
        observe?.cancel()
        val old=player
        player=null
        old?.let { destroyPlayer(it) }
        selected=link
        saved=store.all().find { it.link==link }
        playback=Playback()
        resumeAt=store.position(link)
        panel=Panel.Loading
        listError=false
        Student.preview(link)?.let { syllabus=Student.free(it,store.english) }
        if((syllabus?.at(link) ?: -1)<0) {
            loadJob=lifecycleScope.launch {
                val result=withContext(Dispatchers.IO) {
                    runCatching { Student.outline(Student.fetch(link),link) }.getOrNull()
                }
                if(round==serial && result!=null) {
                    syllabus=result
                    recordVisit()
                }
            }
        }
        val surface=WebView(this).apply {
            configureForStudy()
            // Compose Play and Resume taps are outside the WebView's gesture context.
            settings.mediaPlaybackRequiresUserGesture=false
            if(retry) settings.cacheMode=WebSettings.LOAD_NO_CACHE
            setBackgroundColor(0xff102a25.toInt())
            isVerticalScrollBarEnabled=false
            isHorizontalScrollBarEnabled=false
            overScrollMode=View.OVER_SCROLL_NEVER
            importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            webViewClient=MediaClient(round)
            webChromeClient=VideoChrome()
        }
        player=surface
        surface.loadUrl(link)
        lifecycleScope.launch {
            delay(40000)
            if(round==serial && (panel==Panel.Loading || panel==Panel.Connecting)) fail(Panel.Failed)
        }
    }
    private fun recordVisit() {
        if(panel!=Panel.Ready) return
        val title=syllabus?.all?.find { it.link==selected }?.name ?: return
        store.visit(selected,title)
    }
    private fun rememberPosition() {
        if(selected.isBlank() || !playback.connected) return
        if(playback.ended || (playback.duration>0 && playback.seconds>=playback.duration-3)) {
            store.savePosition(selected,0)
        } else if(playback.seconds>3) store.savePosition(selected,playback.seconds)
    }
    private fun command(action:MediaAction) {
        if(action==MediaAction.Show && panel==Panel.Slow) {
            monitor.show()
            return
        }
        if(!panel.showing) return
        val p=playback
        when(action) {
            MediaAction.Play, MediaAction.Resume -> monitor.play(SystemClock.elapsedRealtime(),p.seconds)
            MediaAction.Pause -> monitor.pause()
            else -> Unit
        }
        val jump=when(action) {
            MediaAction.ForwardTen -> p.seconds+10
            MediaAction.BackTen -> p.seconds-10
            MediaAction.Resume -> resumeAt
            else -> null
        }
        val script=if(jump!=null) {
            val time=jump.coerceIn(0,p.duration.takeIf { it>0 } ?: 86400)
            "m.send('setCurrentTime',"+time+");"+if(action==MediaAction.Resume)"m.send('play')" else ""
        } else if(action==MediaAction.Pause) "m.send('pause')"
        else if(action==MediaAction.Play) "m.send('play')"
        else {
            val next=listOf(1f,1.25f,1.5f,1.75f,2f).firstOrNull { it>p.rate+.01f } ?: 1f
            "m.send('setPlaybackRate',"+next+");"
        }
        player?.evaluateJavascript("(()=>{const m=window.__studyPanel;if(m){"+script+"}})()",null)
    }
    private fun fail(reason:Panel) {
        observe?.cancel()
        if(panel.showing) command(MediaAction.Pause)
        leaveFullscreen()
        panel=reason
    }
    private suspend fun WebView.js(script:String):String? = suspendCancellableCoroutine { task ->
        evaluateJavascript(script) { raw -> if(task.isActive) task.resume(raw) }
    }
    // Start when the document becomes visible. Slow unrelated page resources must not block Play.
    private fun bind(view:WebView,round:Int) {
        if(round!=serial || !panel.observing || view.url!=selected || observe?.isActive==true) return
        observe=lifecycleScope.launch {
            var checkpoint=0
            var bound=false
            var readOutline=false
            while(isActive && round==serial && panel.observing && view.url==selected) {
                if(!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                    delay(350)
                    continue
                }
                if(!bound) bound=view.js(mediaScript)=="true"
                if(round!=serial || !panel.observing || view.url!=selected) break
                if(bound && !readOutline && syllabus==null) {
                    readOutline=true
                    readRenderedOutline(view,round)
                }
                val value=if(bound) Playback.read(view.js("window.__studyPanel?.sample() || null")) else null
                if(round!=serial || !panel.observing || view.url!=selected) break
                if(value==null) bound=false // A client-rendered page can replace its frame after first paint.
                val next=monitor.sample(value,SystemClock.elapsedRealtime())
                if(!next.observing) {
                    fail(next)
                    break
                }
                if(next!=panel) {
                    panel=next
                    view.importantForAccessibility=if(next.showing) View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                        else View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    if(next.showing) {
                        view.invalidate()
                        recordVisit()
                    }
                }
                if(value!=null && next.showing) {
                    val wasPlaying=playback.playing
                    playback=value
                    if(wasPlaying && !value.playing) monitor.pause()
                    if(value.seconds>=resumeAt || value.ended) resumeAt=0
                    if(value.done && syllabus?.all?.find { it.link==selected }?.done==false) {
                        syllabus=syllabus?.let { book -> Syllabus(book.sections.map { s ->
                            s.copy(lessons=s.lessons.map { if(it.link==selected) it.copy(done=true) else it })
                        }) }
                    }
                    if(kotlin.math.abs(value.seconds-checkpoint)>=5 || value.ended && checkpoint!=0) {
                        rememberPosition()
                        checkpoint=if(value.ended) 0 else value.seconds
                    }
                }
                delay(if(next.showing) 800L else 350L)
            }
        }
    }
    // A client-rendered outline can arrive later than the initial HTML response.
    private fun readRenderedOutline(view:WebView,round:Int) {
        view.evaluateJavascript("document.querySelector('.learn-outline')?.outerHTML || ''") { raw ->
            if(round!=serial || syllabus!=null) return@evaluateJavascript
            val link=selected
            lifecycleScope.launch {
                val parsed=withContext(Dispatchers.Default) {
                    runCatching {
                        val outline=JSONTokener(raw).nextValue() as String
                        Student.outline(Jsoup.parseBodyFragment(outline),link)
                    }.getOrNull()
                }
                if(round==serial && syllabus==null) {
                    syllabus=parsed
                    listError=parsed==null
                    recordVisit()
                }
            }
        }
    }
    private inner class MediaClient(private val round:Int):WebViewClient() {
        override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest):Boolean {
            if(!request.isForMainFrame) return false
            val to=request.url.toString()
            if(Site.login(to) && serial==round) fail(Panel.Login)
            return to!=selected
        }
        override fun onPageStarted(view:WebView,url:String?,favicon:Bitmap?) {
            if(round!=serial) return
            observe?.cancel()
            monitor=VideoState()
            if(url!=selected) { view.stopLoading();fail(if(Site.login(url)) Panel.Login else Panel.Failed) }
            else panel=Panel.Loading
        }
        override fun doUpdateVisitedHistory(view:WebView,url:String?,isReload:Boolean) {
            if(round==serial && url!=selected) fail(if(Site.login(url)) Panel.Login else Panel.Failed)
        }
        override fun onPageCommitVisible(view:WebView,url:String?) {
            if(url==selected) bind(view,round)
        }
        override fun onPageFinished(view:WebView,url:String?) {
            if(url==selected) bind(view,round)
        }
        override fun onReceivedError(view:WebView,request:WebResourceRequest,error:WebResourceError) {
            if(round!=serial || !panel.observing) return
            if(request.isForMainFrame || VideoState.embed(request.url.toString())) fail(Panel.Network)
        }
        override fun onReceivedHttpError(view:WebView,request:WebResourceRequest,response:WebResourceResponse) {
            if(round!=serial || !panel.observing) return
            VideoState.http(request.isForMainFrame,request.url.toString(),response.statusCode)?.let(::fail)
        }
        override fun onRenderProcessGone(view:WebView,detail:RenderProcessGoneDetail):Boolean {
            if(round==serial) { leaveFullscreen();panel=Panel.Failed;player=null;observe?.cancel() }
            (view.parent as? ViewGroup)?.removeView(view)
            view.destroy()
            return true
        }
    }
    private inner class VideoChrome:WebChromeClient() {
        override fun onShowCustomView(view:View,callback:CustomViewCallback) {
            if(fullView!=null || !panel.observing) { callback.onCustomViewHidden();return }
            fullView=view;fullCallback=callback
            previousOrientation=requestedOrientation
            view.setBackgroundColor(android.graphics.Color.BLACK)
            addContentView(view,FrameLayout.LayoutParams(-1,-1))
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            WindowCompat.getInsetsController(window,window.decorView).apply {
                systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsetsCompat.Type.systemBars())
            }
            requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        override fun onHideCustomView()=leaveFullscreen()
    }
    private fun leaveFullscreen() {
        val full=fullView ?: return
        fullView=null
        (full.parent as? ViewGroup)?.removeView(full)
        val callback=fullCallback
        fullCallback=null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window,window.decorView).show(WindowInsetsCompat.Type.systemBars())
        requestedOrientation=previousOrientation
        callback?.onCustomViewHidden()
    }
    private fun destroyPlayer(web:WebView) {
        (web.parent as? ViewGroup)?.removeView(web)
        web.stopLoading()
        web.webChromeClient=null
        web.webViewClient=WebViewClient()
        web.destroy()
    }
    override fun onResume() { super.onResume();player?.onResume() }
    override fun onPause() {
        rememberPosition()
        command(MediaAction.Pause)
        player?.onPause()
        super.onPause()
    }
    override fun onDestroy() {
        serial++
        observe?.cancel()
        loadJob?.cancel()
        leaveFullscreen()
        player?.let { destroyPlayer(it) }
        player=null
        super.onDestroy()
    }
}
