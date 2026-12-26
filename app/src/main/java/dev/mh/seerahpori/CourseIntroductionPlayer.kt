package dev.mh.seerahpori

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.roundToInt
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.*
import kotlin.coroutines.cancellation.CancellationException

private fun Context.owner():ComponentActivity? = when(this) {
    is ComponentActivity -> this
    is ContextWrapper -> if(baseContext===this) null else baseContext.owner()
    else -> null
}

/** No classroom progress, persistent identifiers, stream links, downloads or hidden browser. */
@Composable
internal fun CourseIntroductionPlayer(intro:PublicCourseIntroduction,
    reload:(String)->PublicCourseDetail,open:(String)->Unit,close:()->Unit) {
    IntroductionPlayer(intro.course,{ intro.revalidated(reload(intro.course)) },open,close)
}

@Composable
internal fun IntroductionPlayer(page:String,recheck:()->LessonVideo?,open:(String)->Unit,close:()->Unit,
    campaign:Boolean=false) {
    val owner=LocalContext.current.owner()
    val scope=rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var unavailable by remember { mutableStateOf(false) }
    var source by remember { mutableStateOf<LessonVideo?>(null) }
    val currentClose by rememberUpdatedState(close)
    DisposableEffect(owner) {
        val observer=LifecycleEventObserver { _,event-> if(event==Lifecycle.Event.ON_STOP) currentClose() }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }
    Dialog(onDismissRequest=close) {
        Surface {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Label(tr("কোর্সের পরিচিতি","Course introduction"),20)
                val clip=source
                when {
                    unavailable -> Label(tr("পরিচিতি ভিডিওটি এখন চালানো যাচ্ছে না। কোর্সের পাতায় দেখে নিন।",
                        "This introduction could not be played. Check the official course page."),
                        modifier=Modifier.testTag("course-intro-unavailable"))
                    clip!=null && owner!=null -> IntroSurface(owner,clip) { source=null;unavailable=true }
                    checking -> Label(tr("কোর্সের পাতায় ভিডিওটি যাচাই করা হচ্ছে…","Checking the current course page…"))
                    else -> Action(tr("পরিচিতি ভিডিও চালান","Play introduction"),Modifier.testTag("course-intro-play")) {
                        if(!checking) {
                            checking=true
                            scope.launch {
                                val fresh=try { withContext(Dispatchers.IO) { recheck() } }
                                catch(e:CancellationException) { throw e } catch(_:Exception) { null }
                                if(fresh==null || owner==null || !owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
                                    unavailable=true else source=fresh
                                checking=false
                            }
                        }
                    }
                }
                Action(if(campaign) tr("অফিসিয়াল ক্যাম্পেইন দেখুন ↗","Open official campaign ↗") else tr("অফিসিয়াল কোর্স পাতা দেখুন ↗","Open official course page ↗"),
                    Modifier.testTag("course-intro-official")) { close();open(page) }
                Action(if(campaign) tr("ক্যাম্পেইনে ফিরুন","Back to campaign") else tr("কোর্সে ফিরুন","Back to course"),Modifier.testTag("course-intro-close"),onClick=close)
            }
        }
    }
}

@Composable
private fun IntroSurface(owner:ComponentActivity,clip:LessonVideo,failed:()->Unit) {
    val failure by rememberUpdatedState(failed)
    var player by remember { mutableStateOf<AndroidVideo?>(null) }
    var playing by remember { mutableStateOf(false) }
    var volume by remember(clip) { mutableStateOf<Int?>(null) }
    DisposableEffect(owner,clip) {
        val p=runCatching { AndroidVideo(owner,clip,0,publicLessonVolume=true) { failure() } }.getOrNull()
        player=p
        if(p==null) failure()
        onDispose { p?.close() }
    }
    player?.let { p ->
        AndroidView(factory={ p.view },modifier=Modifier.fillMaxWidth().aspectRatio(16f/9f).testTag("course-intro-native-surface"))
        LaunchedEffect(p) {
            try {
                p.start()
                var pictureSeen=false
                var waits=0
                while(isActive) {
                    delay(400)
                    val state=p.snapshot()
                    volume=state.lessonVolume.takeIf { state.connected && state.visible }
                    playing=state.connected && state.visible && state.playing && state.seconds>0
                    if(state.connected && state.visible && (state.seconds>0 || state.ended)) pictureSeen=true
                    if(!pictureSeen && ++waits>=115) {failure();break}
                }
            } catch(e:CancellationException) {throw e} catch(_:Exception) {failure()}
        }
        volume?.let { level ->
            val name=tr("পরিচিতি ভিডিওর ভলিউম","Introduction volume")
            val percent=tr(level.bangla()+"%",level.toString()+"%")
            Label(name+" · "+percent,13)
            Slider(level.toFloat(),{ volume=p.setLessonVolume((it/5f).roundToInt()*5) },
                valueRange=0f..100f,steps=19,
                modifier=Modifier.fillMaxWidth().testTag("intro-volume").semantics {
                    contentDescription=name;stateDescription=percent
                })
        }
        if(playing) Label(tr("ভিডিও চলছে","Video playing"),12,modifier=Modifier.testTag("course-intro-playing"))
    }
}
