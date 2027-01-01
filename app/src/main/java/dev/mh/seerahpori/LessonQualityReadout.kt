package dev.mh.seerahpori

import androidx.media3.common.DeviceInfo
import androidx.media3.common.Player

/** Effective size constraint and Media3 video size, not selection provenance or measured pixels. */
data class LessonQualityReadout(val limit:String?,val reported:String?) {
    companion object {
        internal fun from(player:Player):LessonQualityReadout? {
            if(player.deviceInfo.playbackType!=DeviceInfo.PLAYBACK_TYPE_LOCAL) return null
            val parameters=player.trackSelectionParameters
            val w=parameters.maxVideoWidth
            val h=parameters.maxVideoHeight
            // The SDK sets a two-dimensional ceiling; do not guess what a partial limit means.
            val limit=if(w==Int.MAX_VALUE && h==Int.MAX_VALUE) null
                else if(w in 1 until Int.MAX_VALUE && h in 1 until Int.MAX_VALUE) "$w × $h"
                else return null
            val size=player.videoSize
            val reported=if(size.width>0 && size.height>0) "${size.width} × ${size.height}" else null
            return LessonQualityReadout(limit,reported)
        }
    }
}
