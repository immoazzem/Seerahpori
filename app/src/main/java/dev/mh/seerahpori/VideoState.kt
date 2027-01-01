package dev.mh.seerahpori

import org.json.JSONObject
import java.net.URI

enum class Panel {
    Loading, Connecting, Ready, Slow, Manual, Failed, Login, Denied, Network, MediaError, Stalled,
    NativeIdle, NativeStarting, NativeReady, NativeError;
    val showing get() = this==Ready || this==Manual || this==NativeReady
    val observing get() = this==Loading || this==Connecting || this==Slow || this==Ready || this==Manual
}
enum class MediaAction { BackTen, ForwardTen, Resume, Speed, Pause, Play, Show, Embedded, Android }

/** Only carry a category across the UI boundary. SDK messages may contain request details. */
enum class VideoProblem {
    Unavailable, Connection, Decoder, Protected, Timeout, Player;

    companion object {
        fun classify(message:String):VideoProblem=when {
            message.startsWith("ERROR_CODE_DECOD") -> Decoder
            message.startsWith("ERROR_CODE_DRM_") -> Protected
            message.startsWith("ERROR_CODE_IO_NETWORK_") ||
                message.contains("no internet connection",true) ||
                message.contains("timed out",true) -> Connection
            message.contains("not available",true) || message.contains("forbidden",true) ||
                message.contains("unauthorized",true) -> Unavailable
            else -> Player
        }
    }
}

data class Playback(
    val seconds:Int=0, val duration:Int=0, val rate:Float=1f, val connected:Boolean=false,
    val ended:Boolean=false, val done:Boolean=false, val playing:Boolean=false,
    val visible:Boolean=false, val failed:Boolean=false, val problem:VideoProblem?=null,
    val lessonVolume:Int?=null, val quality:LessonQualityReadout?=null
) {
    companion object {
        fun read(raw:String?):Playback? = runCatching {
            val data=JSONObject(raw ?: "")
            Playback(data.optInt("seconds",0).coerceIn(0,86400),
                data.optInt("duration",0).coerceIn(0,86400),
                data.optDouble("rate",1.0).toFloat().coerceIn(.25f,4f),
                data.optBoolean("connected"),data.optBoolean("ended"),data.optBoolean("done"),
                data.optBoolean("playing"), data.optBoolean("visible"),data.optBoolean("failed"))
        }.getOrNull()
    }
}

/** A loaded page does not imply that its embedded player can render or play. */
internal class VideoState {
    private var waitingSince:Long?=null
    private var playSince:Long?=null
    private var lastSeconds=-1
    private var showUncontrolled=false

    fun play(now:Long, seconds:Int) { playSince=now; lastSeconds=seconds }
    fun pause() { playSince=null }
    fun show() { showUncontrolled=true }

    fun sample(value:Playback?, now:Long):Panel {
        if(value?.failed==true) return Panel.MediaError
        if(value==null || !value.visible || !value.connected) {
            if(waitingSince==null) waitingSince=now
            if(value?.visible==true && showUncontrolled) return Panel.Manual
            if(now-waitingSince!! >= 18000) return if(value?.visible==true) Panel.Slow else Panel.Failed
            return if(value==null) Panel.Loading else Panel.Connecting
        }
        waitingSince=null
        showUncontrolled=false
        if(value.ended || value.seconds!=lastSeconds) {
            playSince=null
            lastSeconds=value.seconds
        }
        if(value.playing && !value.ended && playSince==null) playSince=now
        if(playSince!=null && now-playSince!!>=20000) return Panel.Stalled
        return Panel.Ready
    }

    companion object {
        // Ignore unrelated subresource failures such as fonts, analytics or artwork.
        fun embed(url:String):Boolean = runCatching {
            val uri=URI(url)
            uri.scheme=="https" && uri.rawUserInfo==null && uri.port in listOf(-1,443) &&
                uri.host in setOf("iframe.mediadelivery.net","player.mediadelivery.net","player.bunny.net") &&
                uri.rawPath.startsWith("/embed/")
        }.getOrDefault(false)

        fun http(main:Boolean,url:String,status:Int):Panel? {
            if(!main && !embed(url)) return null
            return when {
                status==401 && main -> Panel.Login
                status==401 || status==403 -> Panel.Denied
                status>=500 -> Panel.Network
                else -> Panel.Failed
            }
        }
    }
}

/** Poll only while resumed. A paused frame can be interactive before the timer advances. */
internal class NativeStartup {
    private var foregroundSamples=0

    fun check(sample:Playback):Panel=when {
        sample.failed -> Panel.NativeError
        sample.visible || (sample.connected && sample.playing && sample.seconds>0) -> Panel.NativeReady
        ++foregroundSamples>=300 -> Panel.NativeError
        else -> Panel.NativeStarting
    }
}
