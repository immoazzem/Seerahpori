package dev.mh.seerahpori

import android.app.Activity
import android.view.View
import net.bunny.api.BunnyStreamApi
import net.bunny.bunnystreamplayer.ui.BunnyStreamPlayer
import net.bunny.bunnystreamplayer.ui.widget.BunnyPlayerView

/** One playback-only SDK instance per lesson. The SDK manages its own media requests. */
internal class AndroidVideo(
    activity:Activity, private val source:LessonVideo, startAt:Int, private val failure:(VideoProblem)->Unit
) {
    val view=BunnyStreamPlayer(activity)
    private val api=BunnyStreamApi.create(activity,source.library)
    private var pendingSeek=startAt
    private var closed=false
    private var hasPicture=false
    private var inAd=false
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
    }

    private val controller:BunnyPlayerView? get()=view.findViewById(net.bunny.player.R.id.player_view)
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
            visible=(inAd || hasPicture) && view.isAttachedToWindow && view.visibility==View.VISIBLE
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
        view.pause()
        api.release()
    }
}
