package dev.mh.seerahpori

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.media.MediaFormat
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.video.VideoFrameMetadataListener
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.bunny.api.settings.domain.model.PlayerSettings
import net.bunny.api.video.domain.model.Video
import net.bunny.bunnystreamplayer.DefaultBunnyPlayer
import net.bunny.bunnystreamplayer.common.BunnyPlayer
import net.bunny.bunnystreamplayer.ui.widget.BunnyPlayerView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/** Geometry and picture identity are different observations. PixelCopy is permitted ONLY on
 * this test's privately created SurfaceView, playing a compile-time-pinned original color field.
 * No link, lesson ID, stream, credentials or surface may be supplied to this test by a caller. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@RunWith(AndroidJUnit4::class)
class QualityRendererControlDeviceTest {
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val fixture = "https://raw.githubusercontent.com/immoazzem/Seerahpori/88d871a73ac0ffd0ddce7333ea11f7be0a5d54fc/tools/fixtures/quality-renderer-control/"
    private fun <T> main(block:()->T):T {
        val r=AtomicReference<Result<T>>()
        inst.runOnMainSync { r.set(runCatching(block)) }
        return r.get().getOrThrow()
    }
    private fun log(text:String) = inst.sendStatus(2,Bundle().apply { putString("stream","\nQuality control: "+text+"\n") })
    private fun tap(rect:Rect) {
        val t=SystemClock.uptimeMillis()
        for(action in intArrayOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP)) {
            val e=MotionEvent.obtain(t,SystemClock.uptimeMillis(),action,rect.exactCenterX(),rect.exactCenterY(),0)
            try { inst.sendPointerSync(e) } finally { e.recycle() }
        }
    }
    private fun tapLabel(label:String) {
        val until=SystemClock.elapsedRealtime()+6000
        while(SystemClock.elapsedRealtime()<until) {
            if(android.os.Build.VERSION.SDK_INT>=33) inst.uiAutomation.clearCache()
            val root=inst.uiAutomation.rootInActiveWindow
            fun match(n:AccessibilityNodeInfo):Rect? {
                if(n.isEnabled && n.isVisibleToUser && n.text?.toString()==label) {
                    val r=Rect(); n.getBoundsInScreen(r); if(!r.isEmpty) return r
                }
                for(i in 0 until n.childCount) n.getChild(i)?.let { child->match(child)?.let { return it } }
                return null
            }
            val rect=if(root!=null && root.packageName?.toString()==inst.targetContext.packageName) match(root) else null
            if(rect!=null) { tap(rect);return }
            SystemClock.sleep(100)
        }
        fail("Visible SDK menu did not have "+label)
    }
    private data class Frame(val ms:Long=-1,val format:String="-",val codec:String="-")
    private data class Check(val at:Long,val playing:Boolean,val cap:String,val input:String,val selected:List<String>,
        val size:String,val surface:String,val geometry:String,val frames:Int,val frame:Frame,val color:String)
    @Test fun calibratedCorrectDeclaration()=measure(false)
    @Test fun calibratedWrongDeclaration()=measure(true)
    private fun measure(mistag:Boolean) {
        val label=if(mistag) "mistag" else "truth"
        val url=fixture+label+"-master.m3u8"  // fixed synthetic files only
        val scenario=ActivityScenario.launch(ComponentActivity::class.java)
        lateinit var view:BunnyPlayerView
        lateinit var owned:SurfaceView
        lateinit var sdk:BunnyPlayer
        lateinit var exo:ExoPlayer
        lateinit var host:FrameLayout
        var fullWidth=0
        val frame=AtomicReference(Frame())
        val listener=object:VideoFrameMetadataListener {
            override fun onVideoFrameAboutToBeRendered(presentationTimeUs:Long,releaseTimeNs:Long,format:Format,mediaFormat:MediaFormat?) {
                fun extent(base:String,lo:String,hi:String):Int {
                    val m=mediaFormat?:return -1
                    return if(m.containsKey(lo) && m.containsKey(hi)) m.getInteger(hi)-m.getInteger(lo)+1
                      else if(m.containsKey(base)) m.getInteger(base) else -1
                }
                frame.set(Frame(presentationTimeUs/1000,""+format.width+"x"+format.height,
                    ""+extent("width","crop-left","crop-right")+"x"+extent("height","crop-top","crop-bottom")))
            }
        }
        var ready=false
        try {
            scenario.onActivity { activity->
                activity.setTheme(R.style.AppTheme)
                val root=FrameLayout(activity)
                host=FrameLayout(activity)
                fullWidth=(activity.resources.displayMetrics.widthPixels/16)*16
                root.addView(host,FrameLayout.LayoutParams(fullWidth,fullWidth/16*9,Gravity.CENTER))
                activity.setContentView(root)
                activity.layoutInflater.inflate(net.bunny.player.R.layout.view_bunny_video_player,host,true)
                view=host.findViewById(net.bunny.player.R.id.player_view)
                owned=view.videoSurfaceView as SurfaceView
                sdk=DefaultBunnyPlayer.getInstance(activity)
                sdk.disableResumePosition()
                // Same claim, play and rebind sequence as the SDK's VOD view. No API/catalog
                // metadata, DRM, ads, accounts, phone/media-volume changes or course item.
                view.bunnyPlayer=sdk
                val settings=PlayerSettings(thumbnailUrl="",controls="settings,play,progress",keyColor=Color.WHITE,
                    captionsFontSize=14,captionsFontColor=null,captionsBackgroundColor=null,uiLanguage="en",
                    showHeatmap=false,fontFamily="sans-serif",playbackSpeeds=listOf(1f),drmEnabled=false,
                    vastTagUrl=null,videoUrl=url,seekPath="",captionsPath="")
                sdk.playVideo(view,Video("synthetic-"+label,1L,"Synthetic color "+label,lengthSeconds=192),
                    emptyMap(),settings,"https://example.invalid","Seerahpori-neutral-QA",null,null)
                view.bunnyPlayer=sdk
                exo=requireNotNull(view.player) as ExoPlayer
                exo.setVideoFrameMetadataListener(listener)
                ready=true
            }
            fun color():String {
                check(main {
                    owned===view.videoSurfaceView && exo===view.player && exo.currentMediaItem?.localConfiguration?.uri.toString()==url
                }) {"Refused a non-fixture surface"}
                if(!main { owned.holder.surface.isValid }) return "not-ready"
                val pixel=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888)
                val done=CountDownLatch(1); val status=AtomicInteger(-1)
                PixelCopy.request(owned,pixel,{ result->status.set(result);done.countDown() },Handler(Looper.getMainLooper()))
                if(!done.await(2,TimeUnit.SECONDS)) error("Synthetic pixel read timed out")
                return try {
                    if(status.get()!=PixelCopy.SUCCESS) "status="+status.get()
                    else { val rgb=pixel.getPixel(0,0);val r=Color.red(rgb);val g=Color.green(rgb);val b=Color.blue(rgb)
                        val band=when {g>170 && r<75 && b<75->"green"; r>170 && b>170 && g<75->"magenta";else->"other" }
                        band+"("+r+","+g+","+b+")"
                    }
                } finally { pixel.recycle() }
            }
            fun sample():Check {
                val pix=color()
                return main {
                    exo.playerError?.let { throw AssertionError("Synthetic play failed: "+it.errorCodeName,it) }
                    val vp=exo.trackSelectionParameters
                    val chosen=exo.currentTracks.groups.filter { it.type==C.TRACK_TYPE_VIDEO }
                        .flatMap { g->(0 until g.length).filter { g.isTrackSelected(it) }.map { g.getTrackFormat(it) } }
                        .map { ""+it.width+"x"+it.height }.distinct()
                    val cnt=exo.videoDecoderCounters
                    cnt?.ensureUpdated()
                    val input=exo.videoFormat; val size=exo.videoSize
                    val ss=exo.surfaceSize
                    Check(exo.currentPosition,exo.isPlaying,""+vp.maxVideoWidth+"x"+vp.maxVideoHeight,
                        input?.let { ""+it.width+"x"+it.height }?:"-",chosen,""+size.width+"x"+size.height,
                        ""+ss.width+"x"+ss.height,""+owned.width+"x"+owned.height,cnt?.renderedOutputBufferCount?:0,frame.get(),pix)
                }
            }
            fun awaitPhase(name:String,timeout:Long, ok:(Check)->Boolean):Check {
                val end=SystemClock.elapsedRealtime()+timeout; var next=0L;var first:Check?=null;var last:Check?=null
                while(SystemClock.elapsedRealtime()<end) {
                    val s=sample();last=s
                    if(SystemClock.elapsedRealtime()>=next) {log(label+" "+name+" pending "+s);next=SystemClock.elapsedRealtime()+10000}
                    if(s.playing && s.frames>0 && ok(s)) {
                        val a=first
                        if(a==null) first=s
                        else if(s.at-a.at>=650 && s.frames-a.frames>=4 && s.frame.ms-a.frame.ms>=400) {
                            log(label+" "+name+" observed "+a+" then "+s);return s
                        }
                    } else first=null
                    SystemClock.sleep(140)
                }
                throw AssertionError(label+" "+name+" failed independently checked output: "+last)
            }
            fun menu(which:String) {
                main { view.showController() }
                var box:Rect?=null;val end=SystemClock.elapsedRealtime()+5000
                while(box==null && SystemClock.elapsedRealtime()<end) {
                    box=main { val button=view.findViewById<View>(net.bunny.player.R.id.bunny_settings)
                        Rect().takeIf { button.isShown && button.isEnabled && button.getGlobalVisibleRect(it) && !it.isEmpty } }
                    if(box==null) SystemClock.sleep(100)
                }
                tap(requireNotNull(box));tapLabel("Quality");tapLabel(which)
            }
            val auto="2147483647x2147483647"
            fun high(s:Check)=s.cap==auto && s.input=="640x360" && s.size=="640x360" &&
                s.frame.codec=="640x360" && s.color.startsWith("green(")
            val first=awaitPhase("initial Auto high",75000,::high)
            // This is a frame container rather than either coded width. Record it; don't infer
            // the delivered rendition from surface dimensions, track lists or UI labels.
            assertNotEquals("640x360",first.surface);assertNotEquals("426x240",first.surface)
            menu("426 x 240")
            val expected=if(mistag) "640x360" else "426x240"
            fun manual(s:Check)=s.cap=="426x240" && s.selected==listOf("426x240") &&
                s.size==expected && s.frame.codec==expected && s.color.startsWith("magenta(") &&
                (mistag || s.input=="426x240")
            val lower=awaitPhase("manual advertised 240",84000,::manual)
            assertTrue(lower.at>=first.at)
            // Resize the test's holder, not the source, selector or player. Output must keep
            // its coded geometry and color even as SF/view destinations change.
            main { val compact=(fullWidth*3/4)/16*16
                host.layoutParams=FrameLayout.LayoutParams(compact,compact/16*9,Gravity.CENTER) }
            val resized=awaitPhase("destination resize",12000){ s->manual(s) && s.surface!=lower.surface && s.geometry!=lower.geometry }
            assertEquals(lower.size,resized.size)
            main { host.layoutParams=FrameLayout.LayoutParams(fullWidth,fullWidth/16*9,Gravity.CENTER) }
            if(!mistag) {
                menu("Auto")
                val resumed=awaitPhase("restored Auto high",84000,::high)
                assertTrue(resumed.at>=lower.at)
                assertTrue("Auto should re-admit both representations",resumed.selected.toSet()==setOf("426x240","640x360"))
            }
        } finally {
            if(ready) main { exo.clearVideoFrameMetadataListener(listener);view.bunnyPlayer=null;sdk.release() }
            scenario.close()
        }
    }
}
