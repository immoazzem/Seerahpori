package dev.mh.seerahpori

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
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
    @Test fun playsPublicPreviewInAndroidPlayer() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("publicPreview")=="yes")
        val test=InstrumentationRegistry.getInstrumentation()
        val ctx=test.targetContext
        assertTrue(ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE).getBoolean("upgradeTest",false))
        val store=StudyStore(ctx)
        val url=courses.first().let { it.preview(it.samples[1]) }
        assertEquals(0,store.position(url))
        val automation=test.uiAutomation
        val activity=test.startActivitySync(Intent(ctx,ClassroomActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(ClassroomActivity.URL,url))
        try {
            val pressed=awaitUntil(50) {
                val root=automation.rootInActiveWindow ?: return@awaitUntil false
                if(root.packageName?.toString()!=ctx.packageName) return@awaitUntil false
                var button=root.findAccessibilityNodeInfosByText("Play lesson").firstOrNull()
                while(button!=null && !button.isClickable) button=button.parent
                button?.performAction(AccessibilityNodeInfo.ACTION_CLICK)==true
            }
            assertTrue("Native Play control was unavailable",pressed)
            assertTrue("Player did not reach its first five-second checkpoint",
                awaitUntil(60) { store.position(url)>=5 && store.recent?.link==url })
        } finally {
            test.runOnMainSync { activity.finish() }
        }
    }
}
