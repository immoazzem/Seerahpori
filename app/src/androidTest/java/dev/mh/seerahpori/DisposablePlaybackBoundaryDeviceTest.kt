package dev.mh.seerahpori

import android.content.Context
import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Fresh instrumentation process on the disposable upgrade emulator, never on a learner's device. */
@RunWith(AndroidJUnit4::class)
class DisposablePlaybackBoundaryDeviceTest {
    @Test fun verifyIndependentProcessAndPrepareSpecifiedFixture() {
        val instrument=InstrumentationRegistry.getInstrumentation()
        val ctx=instrument.targetContext
        val prefs=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        val store=StudyStore(ctx)
        assertTrue(prefs.getBoolean("upgradeTest",false))
        assertTrue(store.english)
        val c=courses.first()
        val target=c.preview(c.samples[1])
        val neighbour=c.preview(c.samples.first())
        val legacy=Site.ROOT+"/learn/example-course/example-class"
        val sentinel=JSONObject().put("link",target).put("title","Pre-existing public fixture").put("note","preserve exactly").toString()
        assertEquals(47,store.position(neighbour))
        assertEquals(83,store.position(legacy))
        assertEquals(listOf(legacy),store.all().map{it.link})
        assertEquals(legacy,store.recent?.link)
        val phase=InstrumentationRegistry.getArguments().getString("fixturePhase")
        when(phase) {
            "verify-absent-and-seed" -> {
                assertFalse("Absent marker must stay absent across processes",prefs.contains("seconds:"+target))
                assertFalse("Absent public recent must stay absent",prefs.contains("last-public"))
                assertTrue(prefs.edit().putInt("seconds:"+target,7).putString("last-public",sentinel).commit())
                assertEquals(7,store.position(target))
                assertEquals(target,store.playbackRecent()?.link)
            }
            "verify-seven" -> {
                assertTrue(prefs.contains("seconds:"+target))
                assertEquals(7,store.position(target))
                assertEquals(sentinel,prefs.getString("last-public",null))
                assertEquals(target,store.playbackRecent()?.link)
            }
            else -> fail("Dedicated disposable-fixture phase required")
        }
        instrument.sendStatus(2,Bundle().apply{putString("stream","\nIndependent process: "+phase+"; sibling=47s, legacy=83s, saved page and language intact\n")})
    }
}
