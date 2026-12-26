package dev.mh.seerahpori

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import net.bunny.bunnystreamplayer.ui.BunnyStreamPlayer
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/** Only on the disposable upgrade emulator. No account, screenshots or playback URLs in logs. */
@RunWith(AndroidJUnit4::class)
class PreviewPlaybackTest {
    private fun awaitUntil(seconds:Int,condition:()->Boolean):Boolean {
        val end=SystemClock.elapsedRealtime()+seconds*1000L
        while(SystemClock.elapsedRealtime()<end) {
            if(condition()) return true
            SystemClock.sleep(500)
        }
        return false
    }
    private fun composeRoot(view:View):SemanticsNode? {
        if(view is RootForTest) return view.semanticsOwner.rootSemanticsNode
        if(view is ViewGroup) for(i in 0 until view.childCount) {
            composeRoot(view.getChildAt(i))?.let { return it }
        }
        return null
    }

    private fun SemanticsNode.tagged(tag:String):SemanticsNode? {
        if(config.getOrNull(SemanticsProperties.TestTag)==tag) return this
        return children.firstNotNullOfOrNull { it.tagged(tag) }
    }

    private fun previewState(url:String):String = try {
        if(LessonVideo.from(Student.fetch(url),url)!=null) "native source present" else "native source missing"
    } catch(e:Exception) { "public request "+e.javaClass.simpleName }

    private fun decoder(view:View):BunnyStreamPlayer? {
        if(view is BunnyStreamPlayer) return view
        if(view is ViewGroup) for(i in 0 until view.childCount) decoder(view.getChildAt(i))?.let{return it}
        return null
    }

    @Test fun playsPublicPreviewInAndroidPlayer() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("publicPreview")=="yes")
        val test=InstrumentationRegistry.getInstrumentation()
        val ctx=test.targetContext
        val prefs=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        assertTrue("Only the disposable upgrade emulator is eligible",prefs.getBoolean("upgradeTest",false))
        val store=StudyStore(ctx)
        val course=courses.first()
        val url=course.preview(course.samples[1])
        val other=course.preview(course.samples.first())
        fun marker(link:String):Int? = if(prefs.contains("seconds:"+link)) store.position(link) else null
        val old=marker(url)
        val otherBefore=marker(other)
        val oldRecent=prefs.getString("last-public",null)
        fun note(message:String)=test.sendStatus(2,Bundle().apply{putString("stream","\nPreview first-play fixture: "+message+"\n")})
        try {
            // Other independent invocations use this same real public lesson. Own just
            // its marker and the public recent slot; leave the sibling and upgrade shelf intact.
            val differentRecent=JSONObject().put("link",other).put("title","Fixture neighbour").toString()
            assertTrue(prefs.edit().remove("seconds:"+url).putString("last-public",differentRecent).commit())
            assertNull(marker(url))
            assertEquals(0,store.position(url))
            assertEquals("The recent assertion must not start satisfied",other,store.playbackRecent()?.link)
            val scenario=ActivityScenario.launch<ClassroomActivity>(
                Intent(ctx,ClassroomActivity::class.java).putExtra(ClassroomActivity.URL,url))
            try {
                var state="waiting for classroom"
                fun controls(click:Boolean):Boolean {
                    var success=false
                    scenario.onActivity { activity ->
                        val view=activity.window.decorView
                        val root=composeRoot(view) ?: return@onActivity
                        val play=root.tagged("start-android-video")
                        state=when {
                            play!=null -> "native play"
                            root.tagged("retry-player")!=null -> "retry"
                            root.tagged("android-player")!=null -> "embedded player"
                            root.tagged("play-pause")!=null -> "playback controls"
                            else -> "loading"
                        }
                        if(click && play!=null) {
                            assertNull("No decoder before the deliberate first Play",decoder(view))
                            success=play.config.getOrNull(SemanticsActions.OnClick)?.action?.invoke()==true
                        }
                    }
                    return success
                }
                if(!awaitUntil(45) { controls(true) }) {
                    fail("Play unavailable, UI state "+state+", "+previewState(url))
                }
                var firstMs=-1L
                var lastMs=-1L
                var durationMs=-1L
                var playing=false
                var saved=0
                var sameRecent=false
                val advanced=awaitUntil(60) {
                    scenario.onActivity { a ->
                        val v=decoder(a.window.decorView)
                        playing=v?.isPlaying()==true
                        lastMs=v?.getCurrentPosition() ?: -1L
                        durationMs=v?.getDuration() ?: -1L
                    }
                    if(firstMs<0 && playing && durationMs>30000 && lastMs>0) firstMs=lastMs
                    saved=store.position(url)
                    sameRecent=store.playbackRecent()?.link==url
                    firstMs>0 && playing && durationMs>30000 && lastMs>=firstMs+1200 &&
                        saved>=5 && abs(lastMs/1000-saved)<=2 && sameRecent
                }
                if(!advanced) {
                    controls(false)
                    fail("First-play checkpoint: first="+firstMs+"ms now="+lastMs+"ms duration="+durationMs+
                        "ms playing="+playing+" saved="+saved+"s recentIsLesson="+sameRecent+" UI="+state)
                }
                note("incoming marker="+(old?.toString() ?: "absent")+"; started at zero with a different recent; "+
                    "real SDK "+firstMs+" -> "+lastMs+"ms, duration="+durationMs+"ms, saved="+saved+"s; new recent="+sameRecent)
            } finally {
                // finish() alone is asynchronous. Let onPause/onStop finish their
                // real checkpoint writes before restoring the exact pre-test keys.
                scenario.close()
                assertEquals(Lifecycle.State.DESTROYED,scenario.state)
            }
        } finally {
            val restore=prefs.edit()
            if(old==null) restore.remove("seconds:"+url) else restore.putInt("seconds:"+url,old)
            if(oldRecent==null) restore.remove("last-public") else restore.putString("last-public",oldRecent)
            assertTrue(restore.commit())
            assertEquals(old,marker(url))
            assertEquals(oldRecent,prefs.getString("last-public",null))
            assertEquals("Unrelated public lesson was modified",otherBefore,marker(other))
        }
    }
}
