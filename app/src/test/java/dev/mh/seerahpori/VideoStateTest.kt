package dev.mh.seerahpori

import org.junit.Assert.*
import org.junit.Test

class VideoStateTest {
    private val visible=Playback(visible=true)
    private val ready=visible.copy(connected=true,duration=403)
    private val player="https://iframe.mediadelivery.net/embed/library/lesson"

    @Test fun pageAndFrameAloneNeverMeanReady() {
        val watch=VideoState()
        assertEquals(Panel.Loading,watch.sample(null,0))
        assertEquals(Panel.Connecting,watch.sample(visible,100))
        assertEquals(Panel.Connecting,watch.sample(ready.copy(visible=false),900))
        assertEquals(Panel.Ready,watch.sample(ready,1300))
    }

    @Test fun slowFrameCanRecoverOrBeShownManually() {
        val watch=VideoState()
        watch.sample(visible,0)
        assertEquals(Panel.Slow,watch.sample(visible,18000))
        watch.show()
        assertEquals(Panel.Manual,watch.sample(visible,19500))
        assertEquals(Panel.Ready,watch.sample(ready,20000))
        assertEquals(Panel.Loading,watch.sample(null,20900))
        assertEquals(Panel.Failed,watch.sample(null,38900))
    }

    @Test fun genuinePlayerFailureDoesNotLeaveABlankFrame() {
        val watch=VideoState()
        assertEquals(Panel.MediaError,watch.sample(visible.copy(failed=true),0))
        assertFalse(Panel.MediaError.showing)
        assertFalse(Panel.Denied.observing)
        assertFalse(Panel.Network.showing)
    }

    @Test fun aPlayTapWithNoProgressCanBeRetried() {
        val watch=VideoState()
        watch.play(10,0)
        assertEquals(Panel.Ready,watch.sample(ready,100))
        assertEquals(Panel.Stalled,watch.sample(ready,20010))
        val next=VideoState()
        next.play(10,0)
        assertEquals(Panel.Ready,next.sample(ready.copy(playing=true,seconds=10),16000))
        assertEquals(Panel.Ready,next.sample(ready.copy(playing=true,seconds=11),25500))
        next.pause()
        assertEquals(Panel.Ready,next.sample(ready.copy(seconds=11),75500))
    }

    @Test fun providerErrorsAreSeparateFromLoginAndIncidentalRequests() {
        assertEquals(Panel.Login,VideoState.http(true,Student.MINE,401))
        assertEquals(Panel.Denied,VideoState.http(false,player,401))
        assertEquals(Panel.Denied,VideoState.http(false,player,403))
        assertEquals(Panel.Network,VideoState.http(false,player,503))
        assertEquals(Panel.Failed,VideoState.http(false,player,404))
        assertNull(VideoState.http(false,"https://iframe.mediadelivery.net/favicon.ico",404))
        assertNull(VideoState.http(false,"https://iframe.mediadelivery.net.example.org/embed/x",404))
        assertNull(VideoState.http(false,"https://site.invalid/metrics",503))
    }

    @Test fun slowStartupAcceptsPausedPicture() {
        val watch=NativeStartup()
        repeat(150) { assertEquals(Panel.NativeStarting,watch.check(Playback())) }
        assertEquals(Panel.NativeReady,watch.check(ready.copy(playing=false)))
        assertFalse(Panel.NativeReady.observing)
        assertTrue(Panel.NativeReady.showing)
    }

    @Test fun unresponsivePlayerOffersFallback() {
        val watch=NativeStartup()
        repeat(299) { assertEquals(Panel.NativeStarting,watch.check(Playback())) }
        assertEquals(Panel.NativeError,watch.check(Playback()))
        assertEquals(Panel.NativeError,NativeStartup().check(ready.copy(failed=true)))
    }

    @Test fun playbackErrorsHaveSafeCategories() {
        assertEquals(VideoProblem.Connection,VideoProblem.classify("No internet connection"))
        assertEquals(VideoProblem.Unavailable,VideoProblem.classify("Video is not available"))
        assertEquals(VideoProblem.Decoder,VideoProblem.classify("ERROR_CODE_DECODING_FAILED: error"))
        assertEquals(VideoProblem.Protected,VideoProblem.classify("ERROR_CODE_DRM_SYSTEM_ERROR"))
        assertEquals(VideoProblem.Player,VideoProblem.classify("Unexpected response ?token=sensitive"))
    }
}
