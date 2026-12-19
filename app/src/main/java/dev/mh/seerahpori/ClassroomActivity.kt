package dev.mh.seerahpori

import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Bundle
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
import org.json.JSONObject
import org.json.JSONTokener
import org.jsoup.Jsoup

enum class Panel { Loading, Ready, Failed, Login }

data class Playback(val seconds:Int=0,val duration:Int=0,val rate:Float=1f,
                    val connected:Boolean=false,val ended:Boolean=false,val done:Boolean=false) {
    companion object {
        fun read(raw:String?):Playback? = runCatching {
            val data=JSONObject(raw ?: "")
            Playback(data.optInt("seconds",0).coerceIn(0,86400),
                data.optInt("duration",0).coerceIn(0,86400),
                data.optDouble("rate",1.0).toFloat().coerceIn(.25f,4f),
                data.optBoolean("connected"),data.optBoolean("ended"),data.optBoolean("done"))
        }.getOrNull()
    }
}
enum class MediaAction { BackTen, ForwardTen, Resume, Speed, Pause }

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
            setBackgroundColor(android.graphics.Color.BLACK)
            alpha=0f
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
            delay(30000)
            if(round==serial && panel==Panel.Loading) panel=Panel.Failed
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
        if(panel!=Panel.Ready) return
        val p=playback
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
        else {
            val next=listOf(1f,1.25f,1.5f,1.75f,2f).firstOrNull { it>p.rate+.01f } ?: 1f
            "m.send('setPlaybackRate',"+next+");"
        }
        player?.evaluateJavascript("(()=>{const m=window.__studyPanel;if(m){"+script+"}})()",null)
    }
    private fun bind(view:WebView,round:Int,attempt:Int=0) {
        if(round!=serial || panel!=Panel.Loading || view.url!=selected) return
        view.evaluateJavascript(mediaScript) { ready ->
            if(round!=serial || panel!=Panel.Loading || view.url!=selected) return@evaluateJavascript
            if(ready!="true") {
                if(attempt<20) view.postDelayed({bind(view,round,attempt+1)},400L) else panel=Panel.Failed
                return@evaluateJavascript
            }
            view.alpha=1f // The opaque loading panel stays in front until the composed frame is ready.
            view.postVisualStateCallback(round.toLong(),object:WebView.VisualStateCallback() {
                override fun onComplete(requestId:Long) {
                    if(round!=serial || view.url!=selected || panel!=Panel.Loading) return
                    view.alpha=1f
                    view.importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                    panel=Panel.Ready
                    recordVisit()
                    if(syllabus==null) readRenderedOutline(view,round)
                    observePlayback(view,round)
                }
            })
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
    private fun observePlayback(view:WebView,round:Int) {
        observe?.cancel()
        observe=lifecycleScope.launch {
            var checkpoint=0
            while(isActive && round==serial && panel==Panel.Ready) {
                if(lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                    view.evaluateJavascript("""(()=>{const m=window.__studyPanel;
                       if(!m||!m.frame.isConnected)return null;
                       return Object.assign({},m.state,{done:!!document.querySelector('.learn-outline__lesson.is-current.is-done')})
                    })()""") { raw ->
                        if(round!=serial || panel!=Panel.Ready) return@evaluateJavascript
                        val value=Playback.read(raw) ?: return@evaluateJavascript
                        playback=value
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
                }
                delay(1000)
            }
        }
    }
    private inner class MediaClient(private val round:Int):WebViewClient() {
        override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest):Boolean {
            if(!request.isForMainFrame) return false
            val to=request.url.toString()
            if(Site.login(to) && serial==round) panel=Panel.Login
            return to!=selected
        }
        override fun onPageStarted(view:WebView,url:String?,favicon:Bitmap?) {
            if(round!=serial) return
            view.alpha=0f
            if(url!=selected) { view.stopLoading();panel=if(Site.login(url)) Panel.Login else Panel.Failed }
            else panel=Panel.Loading
        }
        override fun doUpdateVisitedHistory(view:WebView,url:String?,isReload:Boolean) {
            if(round==serial && url!=selected) {
                view.alpha=0f
                panel=if(Site.login(url)) Panel.Login else Panel.Failed
            }
        }
        override fun onPageFinished(view:WebView,url:String?) {
            if(round==serial && url==selected) bind(view,round)
        }
        override fun onReceivedError(view:WebView,request:WebResourceRequest,error:WebResourceError) {
            if(round==serial && request.isForMainFrame && panel!=Panel.Login) panel=Panel.Failed
        }
        override fun onReceivedHttpError(view:WebView,request:WebResourceRequest,response:WebResourceResponse) {
            if(round==serial && request.isForMainFrame) panel=if(response.statusCode==401) Panel.Login else Panel.Failed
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
            if(fullView!=null || panel==Panel.Failed || panel==Panel.Login) { callback.onCustomViewHidden();return }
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
