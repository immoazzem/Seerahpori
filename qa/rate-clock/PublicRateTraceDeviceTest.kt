package dev.mh.seerahpori

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import net.bunny.bunnystreamplayer.ui.BunnyStreamPlayer
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime

/** Test-only observer: public guest UI and original tolerance, no stream URL or parameter setter. */
@RunWith(AndroidJUnit4::class)
class PublicRateTraceDeviceTest {
    private val inst get()=InstrumentationRegistry.getInstrumentation()
    private fun <T> main(f:()->T):T {
        val result=java.util.concurrent.atomic.AtomicReference<Result<T>>()
        inst.runOnMainSync{ result.set(runCatching(f)) }
        return result.get().getOrThrow()
    }
    private fun <T> find(view:View,p:(View)->T?):T? {
        p(view)?.let{return it}
        if(view is ViewGroup) for(i in 0 until view.childCount) find(view.getChildAt(i),p)?.let{return it}
        return null
    }
    private fun node(n:SemanticsNode,tag:String):SemanticsNode? =
        if(n.config.getOrNull(SemanticsProperties.TestTag)==tag) n
        else n.children.firstNotNullOfOrNull{node(it,tag)}
    private fun active()=ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).singleOrNull()
    private fun root(a:Activity):Pair<View,SemanticsNode>? = find(a.window.decorView) { v->
        val screen:View=v
        (v as? RootForTest)?.let{screen to it.semanticsOwner.rootSemanticsNode}
    }
    private fun picture(a:Activity):View? {
        val id=a.resources.getIdentifier("player_view","id",a.packageName)
        return if(id==0) null else a.findViewById<View>(id)
    }
    private fun until(message:String,timeout:Long=12000,condition:()->Boolean) {
        val end=SystemClock.elapsedRealtime()+timeout
        while(SystemClock.elapsedRealtime()<end) {
            if(condition()) return
            SystemClock.sleep(120)
        }
        fail(message)
    }
    private fun touch(x0:Float,y:Float,x1:Float=x0) {
        val start=SystemClock.uptimeMillis()
        fun event(type:Int,x:Float) {
            val e=MotionEvent.obtain(start,SystemClock.uptimeMillis(),type,x,y,0)
            try{inst.sendPointerSync(e)} finally{e.recycle()}
        }
        event(MotionEvent.ACTION_DOWN,x0)
        if(x1!=x0) for(i in 1..8){SystemClock.sleep(28);event(MotionEvent.ACTION_MOVE,x0+(x1-x0)*i/8)}
        event(MotionEvent.ACTION_UP,x1)
    }
    private fun clickTag(tag:String) {
        until("Missing classroom control: "+tag,60000){main{
            active()?.let(::root)?.let{node(it.second,tag)?.config?.getOrNull(SemanticsActions.OnClick)?.action?.invoke()}==true
        }}
    }
    private data class Tick(val wall:Long,val sdk:Long,val raw:Long,val playing:Boolean,
        val ready:Boolean,val nativeRate:Float,val wrappedRate:Float,val seq:Int)

    private fun stateName(s:Int)=when(s){
        Player.STATE_IDLE->"IDLE";Player.STATE_BUFFERING->"BUFFERING";Player.STATE_READY->"READY"
        Player.STATE_ENDED->"ENDED";else->"unknown("+s+")"
    }
    /** Exercise the classroom's own visible rate button; reading the provider clock/rate is the
     * oracle. The test never sets a rate, asks for a stream URL or changes a real account. */
    @Test fun observeOfferedRatesOnRealPublicLesson() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("publicPreview")=="yes")
        val ctx=inst.targetContext
        val prefs=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        assertTrue(prefs.getBoolean("upgradeTest",false))
        val store=StudyStore(ctx)
        val course=courses.first()
        val lesson=course.preview(course.samples[1])
        val hadMarker=prefs.contains("seconds:$lesson")
        val priorMarker=store.position(lesson)
        assertFalse("Cumulative fixture had no lesson resume marker",hadMarker)
        val lines=mutableListOf<String>()
        fun record(row:String):Int=synchronized(lines){lines.add(row);lines.lastIndex}
        var detach:(()->Unit)?=null
        val scenario=ActivityScenario.launch<ClassroomActivity>(Intent(ctx,ClassroomActivity::class.java).putExtra(ClassroomActivity.URL,lesson))
        try {
            val classroom=main{active() as ClassroomActivity}
            clickTag("start-android-video")
            var player:BunnyStreamPlayer?=null
            until("Public playback not ready for speed selection",60000){main{
                player=find(classroom.window.decorView){it as? BunnyStreamPlayer}
                player?.let{it.isPlaying() && it.getCurrentPosition()>2000 && it.getDuration()>30000}==true
            }}
            val engine=player!!
            val surface=main{picture(classroom) as androidx.media3.ui.PlayerView}
            val decoder=main{requireNotNull(surface.player) as ExoPlayer}
            val audioService=ctx.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
            // Events are timestamped by Media3; the callback's delivery time is logged separately.
            // Use only player state and public numeric telemetry; never log URLs, tokens or track names.
            val trace=object:AnalyticsListener {
                private fun ev(name:String,t:EventTime) {
                    record("EV "+name+" generated="+t.realtimeMs+" delivered="+SystemClock.elapsedRealtime()+
                        " pos="+t.currentPlaybackPositionMs+" bufferedMs="+t.totalBufferedDurationMs)
                }
                override fun onPlaybackStateChanged(t:EventTime,state:Int)=ev("state:"+stateName(state),t)
                override fun onIsPlayingChanged(t:EventTime,isPlaying:Boolean)=ev("playing:"+isPlaying,t)
                override fun onIsLoadingChanged(t:EventTime,isLoading:Boolean)=ev("loading:"+isLoading,t)
                override fun onPlayWhenReadyChanged(t:EventTime,playWhenReady:Boolean,reason:Int)=ev("pwr:"+playWhenReady+":"+reason,t)
                override fun onPlaybackSuppressionReasonChanged(t:EventTime,reason:Int)=ev("suppression:"+reason,t)
                override fun onPlaybackParametersChanged(t:EventTime,p:PlaybackParameters)=ev("parameters:"+p.speed+"/pitch:"+p.pitch,t)
                override fun onPositionDiscontinuity(t:EventTime,old:Player.PositionInfo,new:Player.PositionInfo,reason:Int)=
                    ev("discontinuity:"+reason+"/old:"+old.positionMs+"/new:"+new.positionMs,t)
                override fun onAudioUnderrun(t:EventTime,bytes:Int,bufferMs:Long,sinceFeedMs:Long)=
                    ev("audio-underrun:"+bytes+"/"+bufferMs+"/"+sinceFeedMs,t)
                override fun onAudioPositionAdvancing(t:EventTime,playoutStartSystemTimeMs:Long)=ev("audio-advancing",t)
                override fun onDroppedVideoFrames(t:EventTime,count:Int,elapsedMs:Long)=ev("dropped-video:"+count+"/"+elapsedMs,t)
                override fun onRendererReadyChanged(t:EventTime,index:Int,type:Int,ready:Boolean)=ev("renderer-ready:"+index+"/"+type+"/"+ready,t)
            }
            main{decoder.addAnalyticsListener(trace)}
            detach={main{decoder.removeAnalyticsListener(trace)}}
            fun tick(label:String):Tick=main{
                assertSame("Not the same native decoder",decoder,surface.player)
                val begin=SystemClock.elapsedRealtimeNanos()
                val sdkPos=engine.getCurrentPosition()
                val rawPos=decoder.currentPosition
                val end=SystemClock.elapsedRealtimeNanos()
                val t=(begin+(end-begin)/2)/1_000_000
                val st=decoder.playbackState
                val p=decoder.playbackParameters
                val isPlaying=engine.isPlaying()
                val ready=st==Player.STATE_READY && decoder.isPlaying && decoder.playWhenReady && decoder.playbackSuppressionReason==0
                val wrapperRate=engine.playbackSpeed
                val seq=record("S "+label+" wall="+t+" readUs="+(end-begin)/1000+" sdk="+sdkPos+" raw="+rawPos+
                    " sdkRate="+wrapperRate+" nativeRate="+p.speed+" pitch="+p.pitch+
                    " state="+stateName(st)+" playing="+decoder.isPlaying+" sdkPlaying="+isPlaying+
                    " pwr="+decoder.playWhenReady+" suppression="+decoder.playbackSuppressionReason+
                    " loading="+decoder.isLoading+" bufferedMs="+decoder.totalBufferedDuration+" bufPos="+decoder.bufferedPosition+
                    " frames="+decoder.videoDecoderCounters?.renderedOutputBufferCount+" dropped="+decoder.videoDecoderCounters?.droppedBufferCount+
                    " height="+decoder.videoFormat?.height+" cpuMs="+android.os.Process.getElapsedCpuTime()+
                    " audioFrames="+decoder.audioDecoderCounters?.renderedOutputBufferCount+
                    " audioHz="+decoder.audioFormat?.sampleRate+" audioChannels="+decoder.audioFormat?.channelCount+
                    " playerGain="+decoder.volume+" phoneMusic="+(if(label.startsWith("before-play:") || label.startsWith("end:"))
                        audioService.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) else -1))
                Tick(t,sdkPos,rawPos,isPlaying,ready,p.speed,wrapperRate,seq)
            }
            tick("attach")
            fun rate()=main{engine.playbackSpeed}
            fun at()=main{engine.getCurrentPosition()}
            fun playing()=main{engine.isPlaying()}
            val offered=main{engine.getPlaybackSpeeds().distinct().sorted()}
            val initial=rate()
            fun log(s:String)=inst.sendStatus(2,Bundle().apply{putString("stream","\n"+s+"\n")})
            log("Public SDK rates="+offered+", initial="+initial)
            assertTrue("The selected public preview must offer slower and faster choices",offered.any{it<1f} && 1f in offered && offered.any{it>=2f})
            assertTrue("Initial rate not in this lesson's offered list",initial in offered)
            fun button(n:SemanticsNode,wanted:String):SemanticsNode? =
                if(n.config.getOrNull(SemanticsProperties.Text)?.any{it.text==wanted}==true &&
                    n.config.getOrNull(SemanticsActions.OnClick)!=null) n
                else n.children.firstNotNullOfOrNull{button(it,wanted)}
            fun chooseSpeed(current:Float) {
                val label=current.toString().removeSuffix(".0")+"×"
                var xy:Pair<Float,Float>?=null
                until("No visible learner speed button at "+label){main{
                    val (v,tree)=root(classroom) ?: return@main false
                    val target=button(tree,label) ?: return@main false
                    val b=target.boundsInRoot
                    if(b.width<24*v.resources.displayMetrics.density || b.height<16*v.resources.displayMetrics.density) {
                        // Reveal the same horizontally scrollable transport used on narrow phones.
                        generateSequence(target.parent){it.parent}.firstOrNull{
                            it.config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)!=null
                        }?.config?.getOrNull(SemanticsActions.ScrollBy)?.action?.invoke(500f,0f)
                        false
                    } else {
                        val pos=IntArray(2);v.getLocationOnScreen(pos)
                        xy=Pair(pos[0]+(b.left+b.right)/2,pos[1]+(b.top+b.bottom)/2)
                        true
                    }
                }}
                val (x,y)=requireNotNull(xy)
                tick("tap-rate-from:"+current)
                touch(x,y)
                until("Physical speed-button tap did not change the decoder from "+label){abs(rate()-current)>.01f}
                tick("tap-rate-result:"+rate())
            }
            clickTag("play-pause")
            until("Could not pause before comparing speed choices"){!playing()}
            val paused=at()
            val visited=mutableListOf(initial)
            repeat(offered.size) {
                chooseSpeed(rate())
                val next=rate()
                visited.add(next)
                assertTrue("Not a provider-offered rate: "+next,next in offered)
                assertFalse("Changing speed must not unpause the lesson",playing())
                assertTrue("Changing speed must not seek",abs(at()-paused)<=350)
            }
            log("Public classroom rate cycle="+visited)
            assertEquals("Classroom shortcut cannot reach every speed offered by this lesson: "+visited,offered.toSet(),visited.toSet())
            assertEquals("One complete cycle must return to its initial rate",initial,rate(),.01f)
            fun select(target:Float) {
                repeat(offered.size) { if(abs(rate()-target)<.01f) return; chooseSpeed(rate()) }
                assertEquals(target,rate(),.01f)
            }
            fun measure(target:Float):Boolean {
                select(target)
                val click=tick("before-play:"+target)
                clickTag("play-pause")
                until("Explicit Play at "+target+" did not start"){playing()}
                val started=tick("playing:"+target)
                var firstMatch=0
                var last=started
                // Keep the original 10 x 200ms polling rhythm and 22% strict comparison. At 2x
                // finish all THREE predeclared windows even when the first passes: see every
                // window, including failed ones. No picking a new start on a buffer/state change.
                for(window in 1..3) {
                    val a=tick("start:"+target+":"+window)
                    val outerStart=SystemClock.elapsedRealtime()
                    var uninterrupted=true
                    var readySamples=a.ready
                    var actualRate=abs(a.nativeRate-target)<.01f && abs(a.wrappedRate-target)<.01f
                    repeat(10){i->
                        SystemClock.sleep(200)
                        val p=tick("poll:"+target+":"+window+":"+i)
                        if(!p.playing) uninterrupted=false
                        readySamples=readySamples && p.ready
                        actualRate=actualRate && abs(p.nativeRate-target)<.01f && abs(p.wrappedRate-target)<.01f
                    }
                    val b=tick("end:"+target+":"+window)
                    val elapsed=SystemClock.elapsedRealtime()-outerStart
                    val media=b.sdk-a.sdk
                    val ratio=media.toDouble()/elapsed.coerceAtLeast(1)
                    val matched=uninterrupted && abs(ratio-target)<target*.22
                    if(matched && firstMatch==0) firstMatch=window
                    val pairedWall=b.wall-a.wall
                    record("WINDOW target="+target+" n="+window+" sdkMs="+media+" outerWallMs="+elapsed+
                        " rawMs="+(b.raw-a.raw)+" pairedWallMs="+pairedWall+" legacyRatio="+ratio+" pairedRatio="+
                        (b.raw-a.raw).toDouble()/pairedWall.coerceAtLeast(1)+" legacyMatched="+matched+
                        " legacyPollContinuous="+uninterrupted+" sampledReady="+(readySamples && b.ready)+
                        " actualRate="+(actualRate && abs(b.nativeRate-target)<.01f && abs(b.wrappedRate-target)<.01f)+
                        " seq="+a.seq+":"+b.seq+" wall="+a.wall+":"+b.wall)
                    last=b
                    if(target<1f && firstMatch!=0) break
                }
                record("ALL target="+target+" firstLegacyMatch="+firstMatch+" playTapToLastWallMs="+
                    (last.wall-click.wall)+" playTapToLastRawMs="+(last.raw-click.raw)+" startDelayMs="+(started.wall-click.wall))
                clickTag("play-pause")
                until("Pause after clock measurement"){!playing()}
                tick("paused:"+target)
                return firstMatch!=0
            }
            val slow=measure(offered.first())
            val fast=measure(offered.first { it>=2f })
            select(initial)
            assertTrue("Real-time clock did not meet original 22% gate: slow="+slow+", fast="+fast,slow && fast)
        } finally {
            try {
                detach?.invoke()
                val rows=synchronized(lines){lines.toList()}
                for(chunk in rows.withIndex().chunked(6)) inst.sendStatus(2,Bundle().apply{
                    putString("stream","\n"+chunk.joinToString("\n"){(i,s)->"RATE_TRACE "+i+" "+s}+"\n")
                })
            } finally { try { scenario.close() } finally {
                if(hadMarker) store.savePosition(lesson,priorMarker) else prefs.edit().remove("seconds:$lesson").commit()
            } }
        }
    }
}
