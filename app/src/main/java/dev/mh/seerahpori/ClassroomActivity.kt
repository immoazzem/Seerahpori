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

private data class ClassroomReading(val book:Syllabus?,val video:LessonVideo?,val documents:List<StudyDocument>,
    val tools:List<LessonTool>,val previewCourse:String?)

/** Native classroom. Only the provider's video rectangle is ever exposed by the media surface. */
class ClassroomActivity : ComponentActivity() {
    companion object { const val URL="dev.mh.seerahpori.page" }
    private lateinit var store:StudyStore
    private var selected by mutableStateOf("")
    private var panel by mutableStateOf(Panel.Loading)
    private var syllabus by mutableStateOf<Syllabus?>(null)
    private var resources by mutableStateOf<List<StudyDocument>>(emptyList())
    private var lessonTools by mutableStateOf<List<LessonTool>>(emptyList())
    private var quizTarget by mutableStateOf<String?>(null)
    private var updating by mutableStateOf(false)
    private var refreshJob:Job?=null
    private var discoverJob:Job?=null
    private var previewCourse by mutableStateOf<String?>(null)
    private var listError by mutableStateOf(false)
    private var player by mutableStateOf<WebView?>(null)
    private var nativeSource:LessonVideo?=null
    private var androidVideo by mutableStateOf<AndroidVideo?>(null)
    private var embeddedOnly=false
    private var playback by mutableStateOf(Playback())
    private var resumeAt by mutableIntStateOf(0)
    private var saved by mutableStateOf<Page?>(null)
    private var nativeFullscreen by mutableStateOf(false)
    private var floatingVideo by mutableStateOf(false)
    private var fullView:View?=null
    private var fullCallback:WebChromeClient.CustomViewCallback?=null
    private var previousOrientation=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    private val mediaScript by lazy { assets.open("media-panel.js").bufferedReader().use { it.readText() } }
    private var loadJob:Job?=null
    private var observe:Job?=null
    private var serial=0
    private var historyTicket=0L
    private var accountViewEpoch by mutableIntStateOf(0)
    private var monitor=VideoState()
    private val login=registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if(it.resultCode==RESULT_OK) {
            historyTicket=store.historyTicket()
            playback=Playback()
            resumeAt=0
            syllabus=null
            select(selected)
        }
    }

    private val outlineEntry=registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data=result.data
        val course=Student.preview(selected)?.url
        if(result.resultCode==RESULT_OK && data!=null && course!=null && previewCourse==course &&
            data.getStringExtra(PublicPreviewOutlineActivity.FROM)==selected) {
            data.getStringExtra(PublicPreviewOutlineActivity.CHOICE)?.takeIf {
                it!=selected && Student.preview(it)?.url==course
            }?.let(::select)
        }
    }
    private fun showPublicOutline() {
        val course=previewCourse ?: return
        if(isFinishing || Student.preview(selected)?.url!=course) return
        command(MediaAction.Pause)
        outlineEntry.launch(Intent(this,PublicPreviewOutlineActivity::class.java)
            .putExtra(PublicPreviewOutlineActivity.FROM,selected).putExtra(PublicPreviewOutlineActivity.COURSE,course))
    }

    private fun showPreviewCourseDetails() {
        val link=selected
        val parent=Student.preview(link)?.url ?: return
        if(isFinishing || previewCourse!=parent) return
        command(MediaAction.Pause)
        startActivity(Intent(this,PublicPreviewCourseActivity::class.java).putExtra(PublicPreviewCourseActivity.FROM,link))
    }

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val initial=savedInstanceState?.getString("lesson") ?: intent.getStringExtra(URL)
        if(initial==null || !Student.isMedia(initial)) { finish();return }
        enableEdgeToEdge()
        store=StudyStore(this)
        historyTicket=store.historyTicket()
        onBackPressedDispatcher.addCallback(this,object:OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if(nativeFullscreen || fullView!=null) leaveFullscreen() else finish()
            }
        })
        if(savedInstanceState==null && intent.getBooleanExtra("openQuiz",false)) quizTarget=initial
        select(initial)
        setContent { StudyTheme(store.english) { key(accountViewEpoch) {
            LessonScreen(selected,syllabus,listError,androidVideo?.view ?: player,panel,playback,resumeAt,saved,
                { if(nativeFullscreen || fullView!=null) leaveFullscreen() else finish() },::select,
                { if(panel==Panel.Login) requestSignIn() else openLesson(selected,embeddedOnly) },
                ::command,{ item,remove ->
                    val confirmed=withContext(Dispatchers.IO) {
                        if(remove) store.remove(item.link) else store.save(item)
                    }
                    if(!confirmed) throw BookmarkShelfWriteRefused()
                    saved=store.all().find { it.link==selected }
                },resources,::requestSignIn,lessonTools,
                quizTarget==selected,{quizTarget=null},::refreshProgress,updating,::seek,nativeFullscreen || floatingVideo,::changeLessonVolume,previewCourse,::showPublicOutline,::showPreviewCourseDetails)
        } } }
    }
    override fun onSaveInstanceState(outState:Bundle) {
        outState.putString("lesson",selected)
        super.onSaveInstanceState(outState)
    }
    private fun select(link:String)=openLesson(link,false)
    internal fun useCoursePlayer()=openLesson(selected,true)

    private fun openLesson(link:String,embedded:Boolean) {
        if(!Student.isMedia(link) || (selected.isNotEmpty() && Student.slug(link)!=Student.slug(selected))) return
        rememberPosition()
        leaveFullscreen()
        serial++
        val round=serial
        val retry=selected==link
        monitor=VideoState()
        loadJob?.cancel()
        observe?.cancel()
        androidVideo?.close()
        androidVideo=null
        nativeSource=null
        embeddedOnly=embedded
        val old=player
        player=null
        old?.let { destroyPlayer(it) }
        refreshJob?.cancel()
        discoverJob?.cancel()
        updating=false
        if(link!=selected || !embedded) {
            previewCourse=null
            resources=emptyList()
            lessonTools=emptyList()
        }
        if(link!=quizTarget) quizTarget=null
        selected=link
        saved=store.all().find { it.link==link }
        playback=Playback()
        resumeAt=store.playbackPosition(link,historyTicket)
        panel=Panel.Loading
        listError=false
        Student.preview(link)?.let { syllabus=Student.free(it,store.english) }
        if(embedded) {
            showEmbedded(round,link,retry)
            return
        }
        loadJob=lifecycleScope.launch {
            val result=withContext(Dispatchers.IO) {
                runCatching {
                    val doc=Student.fetch(link)
                    if(doc.selectFirst("#login-page-title-contact,#login-page-title")!=null) throw SignInNeeded()
                    val book=if(Student.lesson(link)!=null) runCatching { Student.outline(doc,link) }.getOrNull() else null
                    val docs=if(book!=null) runCatching { StudyDocuments.resources(doc) }.getOrDefault(emptyList())
                        else emptyList()
                    val tools=if(book!=null) LessonTool.available(doc) else emptyList()
                    ClassroomReading(book,LessonVideo.from(doc,link),docs,tools,PublicPreviewOutlines.source(link,doc))
                }
            }
            if(round!=serial) return@launch
            if(result.exceptionOrNull() is SignInNeeded) {
                fail(Panel.Login)
                return@launch
            }
            val page=result.getOrNull()
            page?.book?.let { syllabus=it }
            resources=page?.documents.orEmpty()
            lessonTools=page?.tools.orEmpty()
            previewCourse=page?.previewCourse
            if(page?.book!=null) discoverIfNeeded(round,link)
            val source=page?.video
            if(source!=null) {
                nativeSource=source
                panel=Panel.NativeIdle
                listError=syllabus==null
            } else showEmbedded(round,link,retry)
        }
    }

    private fun discoverIfNeeded(round:Int,link:String) {
        if(lessonTools.isNotEmpty() || Student.lesson(link)!=link || discoverJob?.isActive==true) return
        discoverJob=lifecycleScope.launch {
            val reader=runCatching { ToolSession(this@ClassroomActivity,link,LessonTool.Notes) }.getOrNull()
                ?: return@launch
            try {
                val available=reader.discover()
                if(round==serial && lessonTools.isEmpty()) lessonTools=available
            } catch(e:CancellationException) { throw e }
            catch(_:Exception) { /* Manual progress refresh can try discovery again. */ }
            finally { reader.close() }
        }
    }

    private fun refreshProgress() {
        if(updating || Student.lesson(selected)!=selected) return
        val link=selected
        val round=serial
        updating=true
        refreshJob=lifecycleScope.launch {
            try {
                val (book,docs,tools)=withContext(Dispatchers.IO) {
                    val doc=Student.fetch(link)
                    Triple(Student.outline(doc,link),StudyDocuments.resources(doc),LessonTool.available(doc))
                }
                if(round!=serial) return@launch
                syllabus=book
                resources=docs
                lessonTools=tools
                discoverIfNeeded(round,link)
            } catch(e:CancellationException) { throw e }
            catch(_:SignInNeeded) { if(round==serial) requestSignIn() }
            catch(_:Exception) {
                if(round==serial) android.widget.Toast.makeText(this@ClassroomActivity,
                    if(store.english) "Couldn’t update progress" else "অগ্রগতি হালনাগাদ করা যায়নি",
                    android.widget.Toast.LENGTH_SHORT).show()
            } finally { if(round==serial) updating=false }
        }
    }

    private fun seek(value:Int) {
        if(!panel.showing || !playback.connected || playback.duration<=0) return
        val seconds=value.coerceIn(0,playback.duration)
        androidVideo?.let { it.seek(seconds);return }
        player?.evaluateJavascript("window.__studyPanel?.send('setCurrentTime',"+seconds+")",null)
    }

    private fun changeLessonVolume(percent:Int) {
        if(panel!=Panel.NativeReady || !playback.connected) return
        val engine=androidVideo ?: return
        playback=playback.copy(lessonVolume=engine.setLessonVolume(percent))
    }

    private fun launchNative(at:Int) {
        val source=nativeSource ?: return
        if(panel!=Panel.NativeIdle || androidVideo!=null) return
        if(source.expires!=null && source.expires<=System.currentTimeMillis()/1000) {
            openLesson(selected,false)
            return
        }
        val round=serial
        panel=Panel.NativeStarting
        fun reject(problem:VideoProblem=VideoProblem.Player) {
            if(round!=serial) return
            rememberPosition()
            leaveFullscreen()
            observe?.cancel()
            androidVideo?.close()
            androidVideo=null
            playback=Playback(problem=problem)
            panel=Panel.NativeError
        }
        try {
            val engine=AndroidVideo(this,source,at,Student.preview(selected)!=null,::reject)
            androidVideo=engine
            // The bundled fullscreen Activity hands off the process-wide decoder. Keep this
            // classroom view attached and let the public player control toggle our viewport.
            engine.handleClassroomFullscreen {
                if(androidVideo===engine && panel==Panel.NativeReady) {
                    if(nativeFullscreen) leaveFullscreen() else {
                        nativeFullscreen=true
                        engine.setFullscreenIcon(true)
                        enterFullscreenWindow()
                    }
                }
            }
            engine.start()
            observe=lifecycleScope.launch {
                var checkpoint=0
                val startup=NativeStartup()
                while(isActive && serial==round && androidVideo===engine) {
                    delay(if(panel==Panel.NativeStarting) 300L else 750L)
                    if(!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) continue
                    val now=runCatching { engine.snapshot() }.getOrNull()
                    if(now==null) {
                        reject()
                        break
                    }
                    if(panel==Panel.NativeStarting) {
                        when(startup.check(now)) {
                            Panel.NativeReady -> {
                                panel=Panel.NativeReady
                                recordVisit()
                            }
                            Panel.NativeError -> {
                                reject(VideoProblem.Timeout)
                                break
                            }
                            else -> Unit
                        }
                    }
                    playback=now
                    if(now.connected && (now.seconds>=resumeAt || now.ended)) resumeAt=0
                    if(now.connected && (kotlin.math.abs(now.seconds-checkpoint)>=5 || now.ended && checkpoint!=0)) {
                        rememberPosition()
                        checkpoint=if(now.ended) 0 else now.seconds
                    }
                }
            }
        } catch(_:Exception) { reject() }
          catch(_:LinkageError) { reject() }
    }

    private fun showEmbedded(round:Int,link:String,retry:Boolean) {
        if(round!=serial) return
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
        if(panel!=Panel.Ready && panel!=Panel.NativeReady) return
        val title=syllabus?.all?.find { it.link==selected }?.name ?: return
        store.visitPlayback(selected,title,historyTicket)
    }
    private fun rememberPosition() {
        if(selected.isBlank()) return
        androidVideo?.let { engine ->
            // An idle/unprepared/recovering player must never erase an earlier resume point.
            if(panel==Panel.NativeReady) engine.checkpointSeconds()?.let { seconds ->
                store.savePlaybackPosition(selected,seconds,historyTicket)
            }
            return
        }
        if(!playback.connected) return
        if(playback.ended || (playback.duration>0 && playback.seconds>=playback.duration-3)) {
            store.savePlaybackPosition(selected,0,historyTicket)
        } else if(playback.seconds>3) store.savePlaybackPosition(selected,playback.seconds,historyTicket)
    }
    private fun command(action:MediaAction) {
        if(action==MediaAction.Embedded) {
            useCoursePlayer()
            return
        }
        if(action==MediaAction.Android) {
            select(selected)
            return
        }
        if(panel==Panel.NativeIdle && (action==MediaAction.Play || action==MediaAction.Resume)) {
            launchNative(if(action==MediaAction.Resume) resumeAt else 0)
            return
        }
        androidVideo?.let {
            it.control(action,resumeAt)
            return
        }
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
    private fun requestSignIn() {
        if(Student.lesson(selected)==selected) fail(Panel.Login)
        login.launch(Intent(this,LoginActivity::class.java))
    }

    private fun fail(reason:Panel) {
        observe?.cancel()
        if(panel.showing) command(MediaAction.Pause)
        leaveFullscreen()
        if(reason==Panel.Login && Student.lesson(selected)==selected) {
            // Close account-backed dialogs, media and cached lesson metadata before another sign-in.
            store.resetPrivateHistory(historyTicket)
            serial++
            loadJob?.cancel()
            refreshJob?.cancel()
            discoverJob?.cancel()
            updating=false
            androidVideo?.close()
            androidVideo=null
            nativeSource=null
            val old=player
            player=null
            old?.let { destroyPlayer(it) }
            syllabus=null
            resources=emptyList()
            lessonTools=emptyList()
            playback=Playback()
            resumeAt=0
            accountViewEpoch++
        }
        panel=reason
    }
    private suspend fun WebView.js(script:String):String? = suspendCancellableCoroutine { task ->
        evaluateJavascript(script) { raw -> if(task.isActive) task.resume(raw) }
    }
    // Start when the document becomes visible. Slow unrelated page resources must not block Play.
    private fun bind(view:WebView,round:Int) {
        if(round!=serial || !panel.observing || !LessonVideo.samePage(view.url,selected) || observe?.isActive==true) return
        observe=lifecycleScope.launch {
            var checkpoint=0
            var bound=false
            var readOutline=false
            while(isActive && round==serial && panel.observing && LessonVideo.samePage(view.url,selected)) {
                if(!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                    delay(350)
                    continue
                }
                if(!bound && !embeddedOnly) {
                    // Some lessons add the authorized frame only after the document renders.
                    val raw=view.js("""(function(){
                        if(document.querySelector('#login-page-title-contact,#login-page-title')) return '';
                        var a=document.querySelector('a.learn-outline__lesson.is-current[href]');
                        if(a && (a.origin!==location.origin || a.pathname!==location.pathname)) return '';
                        var frames=document.querySelectorAll('.learn-player iframe,iframe.learn-player');
                        return frames.length===1 ? frames[0].src : '';
                    })()""")
                    if(round!=serial || !LessonVideo.samePage(view.url,selected)) break
                    val url=runCatching { JSONTokener(raw).nextValue() as String }.getOrNull()
                    val source=url?.let(LessonVideo::parse)
                    if(source!=null) {
                        if(syllabus==null) readRenderedOutline(view,round)
                        nativeSource=source
                        player=null
                        panel=Panel.NativeIdle
                        view.webViewClient=WebViewClient()
                        destroyPlayer(view)
                        break
                    }
                }
                if(!bound) bound=view.js(mediaScript)=="true"
                if(round!=serial || !panel.observing || !LessonVideo.samePage(view.url,selected)) break
                if(bound && !readOutline && syllabus==null) {
                    readOutline=true
                    readRenderedOutline(view,round)
                }
                val value=if(bound) Playback.read(view.js("window.__studyPanel?.sample() || null")) else null
                if(round!=serial || !panel.observing || !LessonVideo.samePage(view.url,selected)) break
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
                    if(parsed!=null) discoverIfNeeded(round,link)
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
            return !LessonVideo.samePage(to,selected)
        }
        override fun onPageStarted(view:WebView,url:String?,favicon:Bitmap?) {
            if(round!=serial) return
            observe?.cancel()
            monitor=VideoState()
            if(!LessonVideo.samePage(url,selected)) { view.stopLoading();fail(if(Site.login(url)) Panel.Login else Panel.Failed) }
            else panel=Panel.Loading
        }
        override fun doUpdateVisitedHistory(view:WebView,url:String?,isReload:Boolean) {
            if(round==serial && !LessonVideo.samePage(url,selected)) fail(if(Site.login(url)) Panel.Login else Panel.Failed)
        }
        override fun onPageCommitVisible(view:WebView,url:String?) {
            if(LessonVideo.samePage(url,selected)) bind(view,round)
        }
        override fun onPageFinished(view:WebView,url:String?) {
            if(LessonVideo.samePage(url,selected)) bind(view,round)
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
            view.setBackgroundColor(android.graphics.Color.BLACK)
            addContentView(view,FrameLayout.LayoutParams(-1,-1))
            enterFullscreenWindow()
        }
        override fun onHideCustomView()=leaveFullscreen()
    }
    private fun enterFullscreenWindow() {
        previousOrientation=requestedOrientation
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window,window.decorView).apply {
            systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
    private fun leaveFullscreen() {
        if(fullView==null && !nativeFullscreen) return
        if(nativeFullscreen) {
            nativeFullscreen=false
            androidVideo?.setFullscreenIcon(false)
        }
        fullView?.let{(it.parent as? ViewGroup)?.removeView(it)}
        fullView=null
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
    // The SDK's visible PiP button supplies its own source rectangle and aspect ratio.
    // Do not auto-enter on Home or allow a private, idle or embedded classroom to float.
    override fun enterPictureInPictureMode(params:android.app.PictureInPictureParams):Boolean {
        if(androidVideo==null || panel!=Panel.NativeReady) return false
        if(Student.preview(selected)==null) {
            android.widget.Toast.makeText(this,
                if(store.english) "Picture-in-picture is available for free preview lessons."
                else "শুধু ফ্রি ক্লাস ছোট উইন্ডোতে দেখা যায়।",android.widget.Toast.LENGTH_SHORT).show()
            return false
        }
        return super.enterPictureInPictureMode(params)
    }

    override fun onPictureInPictureModeChanged(inPip:Boolean,newConfig:android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(inPip,newConfig)
        floatingVideo=inPip
        // The system owns the floating-window controls. Keep the same decoder/AndroidView
        // attached, without the course list or the SDK buttons over the small picture.
        androidVideo?.view?.controlsEnabled=!inPip
    }

    override fun onResume() {
        super.onResume()
        if(Student.lesson(selected)==selected && !store.historyIsCurrent(historyTicket) && panel!=Panel.Login) {
            fail(Panel.Login)
        }
        player?.onResume()
    }
    override fun onPause() {
        // Bunny marks its own lifecycle pause as resumable. A public explicit pause clears that
        // flag; returning to the classroom must not restart audio until the learner taps Play.
        // Android also sends onPause on entry to explicit PiP. Starting from Pause
        // must not start audio; starting from Play keeps the SDK's existing state.
        if(!isInPictureInPictureMode) androidVideo?.control(MediaAction.Pause,0)
        rememberPosition()
        if(player!=null) command(MediaAction.Pause)
        player?.onPause()
        super.onPause()
    }
    override fun onStop() {
        // Dismissing the pinned window can skip a second onPause. The live decoder,
        // not the time shown on entry to PiP, owns the final local bookmark.
        if(androidVideo!=null) {
            androidVideo?.control(MediaAction.Pause,0)
            rememberPosition()
        }
        super.onStop()
    }
    override fun onDestroy() {
        serial++
        observe?.cancel()
        loadJob?.cancel()
        leaveFullscreen()
        androidVideo?.close()
        androidVideo=null
        nativeSource=null
        player?.let { destroyPlayer(it) }
        player=null
        super.onDestroy()
    }
}
