package dev.mh.seerahpori

import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.view.accessibility.AccessibilityWindowInfo
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage

/** One-run, read-only boundary observations. No calls to play, pause, performClick, or enterPiP.
 * In Bunny 4.2.2 bunny_pip has an OnClickListener but no OnTouchListener. Our listener
 * always returns false so Android's ImageButton and the SDK own the original click.
 * Use uptime for all event ordering; report only numeric/enum public-player diagnostics.
 */
internal class PipReentryTrace(
    private val activity:ClassroomActivity, private val player:Player, val mode:String
) {
    private val previousCallback=requireNotNull(activity.window.callback)
    private val buttonId=activity.resources.getIdentifier("bunny_pip","id",activity.packageName)
    private var observed:View?=null
    private var ordinal=0
    private var expandAt:Long?=null
    private fun ms()=SystemClock.uptimeMillis()
    private fun write(s:String) {
        Log.i("SeerahPipQA","t="+ms()+" test="+mode+" entry="+ordinal+" "+s)
    }
    private val callback=object:Window.Callback by previousCallback {
        override fun dispatchTouchEvent(e:MotionEvent):Boolean {
            if(e.actionMasked==MotionEvent.ACTION_DOWN || e.actionMasked==MotionEvent.ACTION_UP)
                write("window.pointer="+MotionEvent.actionToString(e.actionMasked)+" raw="+e.rawX+","+e.rawY)
            return previousCallback.dispatchTouchEvent(e)
        }
    }
    private val listener=object:Player.Listener {
        override fun onIsPlayingChanged(isPlaying:Boolean){ write("media.isPlaying="+isPlaying+" clock="+player.currentPosition) }
        override fun onPlayWhenReadyChanged(playWhenReady:Boolean,reason:Int){ write("media.playWhenReady="+playWhenReady+" reason="+reason) }
        override fun onPlaybackStateChanged(playbackState:Int){ write("media.state="+playbackState) }
        override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason:Int){ write("media.suppression="+playbackSuppressionReason) }
        override fun onPlayerError(error:PlaybackException){ write("media.errorCode="+error.errorCode) }
    }
    init { activity.window.callback=callback;player.addListener(listener);bind() }
    private fun button():View?=if(buttonId==0) null else activity.findViewById<View>(buttonId)
    private fun bind() {
        val target=button() ?: return
        if(observed===target) return
        observed?.setOnTouchListener(null)
        observed=target
        target.setOnTouchListener { _,e->
            if(e.actionMasked==MotionEvent.ACTION_DOWN || e.actionMasked==MotionEvent.ACTION_UP || e.actionMasked==MotionEvent.ACTION_CANCEL)
                write("provider.button.pointer="+MotionEvent.actionToString(e.actionMasked)+" local="+e.x+","+e.y)
            false
        }
    }
    private fun stage()=ActivityLifecycleMonitorRegistry.getInstance().getLifecycleStageOf(activity)
    private fun rect(v:View?):Rect?=v?.let{Rect().takeIf{r->v.isShown && v.getGlobalVisibleRect(r) && !r.isEmpty}}
    private fun screenRect(v:View?):Rect?=v?.let {
        val xy=IntArray(2);it.getLocationOnScreen(xy)
        Rect().takeIf{r->it.isShown && it.getLocalVisibleRect(r) && !r.isEmpty}?.apply{offset(xy[0],xy[1])}
    }
    private fun alpha(v:View?):Float {
        var current=v;var value=1f
        while(current!=null){value*=current.alpha;current=current.parent as? View}
        return value
    }
    fun expandAccepted(){ expandAt=ms();write("system.expand.accepted") }
    fun point(label:String) {
        write("boundary="+label+" phase="+stage()+" focus="+activity.hasWindowFocus()+" pip="+activity.isInPictureInPictureMode+
            " sdkClock="+player.currentPosition+" playing="+player.isPlaying+" ready="+player.playWhenReady+
            " state="+player.playbackState+" suppressed="+player.playbackSuppressionReason+" error="+player.playerError?.errorCode)
    }
    /** Sole difference in the separately identified comparison arm. No touch or player action here. */
    fun stableKey():String? {
        val v=button() ?: return null
        if(stage()!=Stage.RESUMED || !activity.hasWindowFocus() || activity.isInPictureInPictureMode ||
            !v.isAttachedToWindow || !v.isEnabled || !v.isClickable || alpha(v)<.98f) return null
        val r=rect(v) ?: return null
        return r.toShortString()+":"+(screenRect(v)?.toShortString() ?: return null)
    }
    fun arming(number:Int,chosen:Rect) {
        ordinal=number;bind()
        val v=button()
        val root=IntArray(2);activity.window.decorView.getLocationOnScreen(root)
        write("single.tap target="+chosen.toShortString()+" freshRoot="+rect(v)?.toShortString()+" freshScreen="+screenRect(v)?.toShortString()+
            " decorOrigin="+root.contentToString()+" elapsedSinceExpand="+(expandAt?.let{ms()-it} ?: -1L)+
            " phase="+stage()+" focus="+activity.hasWindowFocus()+" shown="+v?.isShown+" enabled="+v?.isEnabled+
            " clickable="+v?.isClickable+" hasClick="+v?.hasOnClickListeners()+" alpha="+alpha(v))
    }
    /** Collected only after the assertion already failed; don't change the input race by querying SystemUI before the tap. */
    fun failedWindows(windows:List<AccessibilityWindowInfo>) {
        write("failure.windows="+windows.sortedByDescending{it.layer}.joinToString(";"){w->
            val box=Rect().also{w.getBoundsInScreen(it)}
            "type:"+w.type+"/layer:"+w.layer+"/focus:"+w.isFocused+"/active:"+w.isActive+
                "/pip:"+w.isInPictureInPictureMode+"/box:"+box.toShortString()
        })
    }
    fun close() {
        if(activity.window.callback===callback) activity.window.callback=previousCallback
        observed?.setOnTouchListener(null);player.removeListener(listener)
    }
}
