package dev.mh.seerahpori

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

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

    @Test fun playsPublicPreviewInAndroidPlayer() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("publicPreview")=="yes")
        val test=InstrumentationRegistry.getInstrumentation()
        val ctx=test.targetContext
        assertTrue(ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE).getBoolean("upgradeTest",false))
        val store=StudyStore(ctx)
        val url=courses.first().let { it.preview(it.samples[1]) }
        assertEquals(0,store.position(url))
        val activity=test.startActivitySync(Intent(ctx,ClassroomActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(ClassroomActivity.URL,url))
        try {
            var state="waiting for classroom"
            fun controls(click:Boolean):Boolean {
                var success=false
                test.runOnMainSync {
                    val root=composeRoot(activity.window.decorView) ?: return@runOnMainSync
                    val play=root.tagged("start-android-video")
                    state=when {
                        play!=null -> "native play"
                        root.tagged("retry-player")!=null -> "retry"
                        root.tagged("android-player")!=null -> "embedded player"
                        root.tagged("play-pause")!=null -> "playback controls"
                        else -> "loading"
                    }
                    if(click) success=play?.config?.getOrNull(SemanticsActions.OnClick)?.action?.invoke()==true
                }
                return success
            }
            if(!awaitUntil(45) { controls(true) }) {
                fail("Play unavailable, UI state $state, "+previewState(url))
            }
            if(!awaitUntil(60) { store.position(url)>=5 && store.playbackRecent()?.link==url }) {
                controls(false)
                val advanced=store.position(url)>=5
                val currentRecent=store.playbackRecent()?.link==url
                fail("Preview checkpoint failed: advanced=$advanced, visibleRecent=$currentRecent, UI state $state")
            }
        } finally {
            test.runOnMainSync { activity.finish() }
        }
    }
}
