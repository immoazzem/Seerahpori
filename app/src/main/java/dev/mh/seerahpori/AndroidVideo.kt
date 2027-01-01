package dev.mh.seerahpori

import android.app.Activity
import android.view.View
import androidx.media3.common.DeviceInfo
import androidx.media3.common.Player
import net.bunny.bunnystreamplayer.common.BunnyPlayer
import kotlin.math.roundToInt
import net.bunny.api.BunnyStreamApi
import net.bunny.bunnystreamplayer.ui.BunnyStreamPlayer
import net.bunny.bunnystreamplayer.ui.widget.BunnyPlayerView

/** One playback-only SDK instance per lesson. The SDK manages its own media requests. */
internal class AndroidVideo(
    activity:Activity, private val source:LessonVideo, startAt:Int, private val publicLessonVolume:Boolean=false,
    private val failure:(VideoProblem)->Unit
) {
    val view=BunnyStreamPlayer(activity)
    private val api=BunnyStreamApi.create(activity,source.library)
    private var pendingSeek=startAt
    private var closed=false
    private var hasPicture=false
    private var inAd=false
    private var lastAudible=1f
    private var wasMuted=false
    init {
        view.bunny=api
        view.isSaveEnabled=false
        view.disableResumePosition()
        view.onPlaybackError={ message ->
            val problem=VideoProblem.classify(message)
            view.post { if(!closed) failure(problem) }
        }
        view.onVideoSizeChanged={ w,h -> if(w>0 && h>0) hasPicture=true }
        view.onAdPlayingChanged={ inAd=it }
        if(publicLessonVolume) view.onMutedChanged={ muted ->
            // The stock SDK icon unmutes to 1.0. Restore this lesson's last audible gain
            // only on a genuine unmute, not on a setting/view refresh or on a cast device.
            val sdk=volumePlayer()
            if(sdk!=null && !muted && wasMuted && sdk.getVolume()!=lastAudible) sdk.setVolume(lastAudible)
            wasMuted=sdk!=null && muted
        }
    }

    private val controller:BunnyPlayerView? get()=view.findViewById(net.bunny.player.R.id.player_view)
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun volumePlayer():BunnyPlayer? {
        if(!publicLessonVolume || closed || inAd) return null
        val surface=controller ?: return null
        val sdk=surface.bunnyPlayer ?: return null
        val player=surface.player ?: return null
        return sdk.takeIf {
            it.currentPlayer===player && it.playerSettings?.volumeEnabled==true &&
                player.deviceInfo.playbackType==DeviceInfo.PLAYBACK_TYPE_LOCAL &&
                player.isCommandAvailable(Player.COMMAND_GET_VOLUME) && player.isCommandAvailable(Player.COMMAND_SET_VOLUME)
        }
    }

    // Optional observation only. Never set a track override or touch the media to measure size.
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun qualityReadout():LessonQualityReadout? {
        if(!publicLessonVolume || closed || inAd) return null
        return try {
            val surface=controller ?: return null
            val player=surface.player ?: return null
            if(surface.bunnyPlayer?.currentPlayer!==player) return null
            LessonQualityReadout.from(player)
        } catch(_:RuntimeException) { null } // Telemetry unavailability must not stop the lesson.
    }

    private fun volumePercent():Int? {
        val gain=volumePlayer()?.getVolume()?.takeIf { it.isFinite() && it in 0f..1f } ?: return null
        if(gain>0f) lastAudible=gain
        return (gain*100f).roundToInt()
    }

    /** Only changes the active lesson's player. Mute/unmute also updates the SDK's icon. */
    fun setLessonVolume(percent:Int):Int? {
        val sdk=volumePlayer() ?: return null
        val gain=percent.coerceIn(0,100)/100f
        if(gain==0f) {
            if(!sdk.isMuted()) {
                lastAudible=sdk.getVolume()
                sdk.mute()
            }
        } else {
            lastAudible=gain
            if(sdk.isMuted()) sdk.unmute()
            if(sdk.getVolume()!=gain) sdk.setVolume(gain)
        }
        return volumePercent()
    }

    /** Use the SDK's real fullscreen button; retain captions, speed, quality and ad controls. */
    fun handleClassroomFullscreen(toggle:()->Unit) {
        controller?.fullscreenListener=object:BunnyPlayerView.FullscreenListener {
            override fun onFullscreenToggleClicked()=toggle()
        }
    }
    fun setFullscreenIcon(enabled:Boolean) { controller?.isFullscreen=enabled }

    fun start() {
        check(!closed)
        view.playVideo(videoId=source.id,libraryId=source.library,token=source.token,expires=source.expires)
    }

    fun snapshot():Playback {
        val duration=(view.getDuration()/1000L).coerceIn(0L,86400L).toInt()
        if(pendingSeek>0 && duration>0 && !inAd && hasPicture) {
            view.seekTo(pendingSeek.coerceAtMost(duration-1)*1000L)
            pendingSeek=0
        }
        return Playback(
            seconds=(view.getCurrentPosition()/1000L).coerceIn(0L,86400L).toInt(),
            duration=duration, rate=view.playbackSpeed, playing=view.isPlaying(), ended=view.isEnded(),
            connected=!inAd && duration>0 && pendingSeek==0,
            visible=(inAd || hasPicture) && view.isAttachedToWindow && view.visibility==View.VISIBLE,
            lessonVolume=volumePercent(), quality=qualityReadout()
        )
    }

    /** Read the decoder clock without applying a pending startup seek or sampling an advert. */
    fun checkpointSeconds():Int? {
        if(closed || inAd || pendingSeek>0) return null
        val duration=view.getDuration()
        val position=view.getCurrentPosition()
        if(duration<=0 || position<0) return null
        val seconds=(position.coerceAtMost(duration)/1000L).coerceAtMost(86400L).toInt()
        return if(view.isEnded() || position>=duration-3000L || seconds<=3) 0 else seconds
    }

    fun seek(seconds:Int) {
        if(!closed && !inAd) view.seekTo((seconds*1000L).coerceIn(0L,view.getDuration().coerceAtLeast(0L)))
    }

    fun control(action:MediaAction,at:Int) {
        if(closed) return
        when(action) {
            MediaAction.Pause -> view.pause()
            MediaAction.Play -> view.play()
            MediaAction.BackTen -> if(!inAd) view.seekTo((view.getCurrentPosition()-10000L).coerceAtLeast(0L))
            MediaAction.ForwardTen -> if(!inAd) view.seekTo((view.getCurrentPosition()+10000L).coerceIn(0L,view.getDuration().coerceAtLeast(0L)))
            MediaAction.Resume -> if(!inAd) {
                view.seekTo(at*1000L)
                view.play()
            }
            MediaAction.Speed -> if(!inAd) {
                val rates=view.getPlaybackSpeeds().sorted()
                // Wrap to this lesson’s lowest offered speed, not a hard-coded normal speed.
                (rates.firstOrNull { it>view.playbackSpeed+.01f } ?: rates.firstOrNull())?.let { view.playbackSpeed=it }
            }
            else -> Unit
        }
    }

    fun close() {
        if(closed) return
        closed=true
        view.onPlaybackError=null
        view.onVideoSizeChanged=null
        view.onAdPlayingChanged=null
        if(publicLessonVolume) view.onMutedChanged=null
        view.pause()
        api.release()
    }
}
