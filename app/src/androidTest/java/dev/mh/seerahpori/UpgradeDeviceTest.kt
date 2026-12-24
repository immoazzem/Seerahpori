package dev.mh.seerahpori

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Run on a disposable emulator with both versions signed by the same debug key. */
@RunWith(AndroidJUnit4::class)
class UpgradeDeviceTest {
    @Test fun keepsStudyDataAcrossPackageReplacement() {
        val phase=InstrumentationRegistry.getArguments().getString("upgradePhase")
        assumeTrue(phase=="seed" || phase=="verify")
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val pref=context.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        val installed=context.packageManager.getPackageInfo(context.packageName,0).versionName
        val store=StudyStore(context)
        val item=Page(Site.ROOT+"/learn/example-course/example-class","Study sample","পড়া চালিয়ে যাব")
        val publicPreview=courses.first().let { it.preview(it.samples.first()) }
        if(phase=="seed") {
            assertEquals("0.4.0",installed)
            assertTrue("Use a clean emulator",pref.all.isEmpty())
            store.english=true
            store.save(item)
            store.visit(item.link,item.title)
            store.savePosition(item.link,83)
            store.savePosition(publicPreview,47)
            // Wait for the asynchronous preference writes before replacing the APK.
            assertTrue(pref.edit().putBoolean("upgradeTest",true).commit())
        } else {
            assertEquals("0.5.0",installed)
            assertTrue(pref.getBoolean("upgradeTest",false))
            assertEquals(47,store.playbackPosition(publicPreview,store.historyTicket()))
            assertEquals(0,store.playbackPosition(item.link,store.historyTicket()))
        }
        assertTrue(store.english)
        assertEquals(listOf(item),store.all())
        assertEquals(item.copy(note=""),store.recent)
        assertEquals(83,store.position(item.link))
        assertEquals(47,store.position(publicPreview))
    }
}
