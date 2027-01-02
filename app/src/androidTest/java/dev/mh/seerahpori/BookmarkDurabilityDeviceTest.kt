package dev.mh.seerahpori

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.Looper
import android.os.Process
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Explicitly opt-in, disposable emulator ONLY. No actual "shelf" prefs used here.
 * Real Android preference storage for initial/cold readback; controlled test-only
 * Editor boundary for pending/failure (NOT a claim that real disk scheduling is reproducible).
 * The current product is expected to fail the deferred/failure gates.
 */
@RunWith(AndroidJUnit4::class)
class BookmarkDurabilityDeviceTest {
    private val args get()=InstrumentationRegistry.getArguments()
    private val ctx get()=InstrumentationRegistry.getInstrumentation().targetContext
    private val id get()=requireNotNull(args.getString("qaId")).also { check(it.matches(Regex("[0-9a-f]{12}"))) }
    private val action get()=requireNotNull(args.getString("qaAction")).also { check(it in setOf("save","delete")) }
    private val mode get()=requireNotNull(args.getString("qaMode")).also { check(it in setOf("normal","deferred")) }
    private val marker get()=File(ctx.filesDir,"qa-bookmark-durability-"+id)
    private val a get()=courses.first().let { it.preview(it.samples[0]) }
    private val b get()=courses.first().let { it.preview(it.samples[1]) }
    private val original get()=Page(a,"Original title","পুরোনো নোট")
    private val changed get()=Page(a,"Changed title","নতুন নোট\n\"quoted\" 📚")
    private val neighbor get()=Page(b,"Neighbor","Keep this note")

    private fun guard() {
        check(args.getString("qaDisposable")=="YES")
        check(ctx.packageName=="dev.mh.seerahpori")
        // Test harness has no authority to run on a physical handset.
        check(android.os.Build.FINGERPRINT.startsWith("generic") ||
            android.os.Build.MODEL.contains("sdk_gphone",ignoreCase=true)) { "Disposable emulator required" }
        check(Looper.myLooper()!=Looper.getMainLooper()) { "Do not block the UI thread" }
    }
    private fun disk(alias:String=id):SharedPreferences =
        ctx.getSharedPreferences("qa_bookmark_durability_"+alias,Context.MODE_PRIVATE)
    private fun target(alias:String=id):SharedPreferences =
        ctx.getSharedPreferences("qa_bookmark_durability_target_"+alias,Context.MODE_PRIVATE)
    private fun store(prefs:SharedPreferences,bookmarks:SharedPreferences)=StudyStore(object:ContextWrapper(ctx) {
        override fun getSharedPreferences(name:String?,mode:Int):SharedPreferences {
            check(mode==Context.MODE_PRIVATE)
            return when(name) {
                "shelf" -> prefs
                "bookmarks-v1" -> bookmarks
                else -> error("Unexpected preference namespace")
            }
        }
    })
    private fun row(page:Page)=JSONObject().put("link",page.link).put("title",page.title).put("note",page.note)
    private fun seedCompletedMigration(prefs:SharedPreferences,bookmarks:SharedPreferences):String {
        assertTrue("New test aliases required; do not overwrite previous fixtures",prefs.all.isEmpty()&&bookmarks.all.isEmpty())
        val state=JSONArray()
            .put(row(original).put("extension","selected-extra"))
            .put(JSONObject().put("kind","future-record").put("payload","opaque-neighbor"))
            .put(row(neighbor).put("extension","neighbor-extra"))
            .toString()
        // Seed a completed migration on the test worker so the held gate isolates
        // the REQUESTED mutation, not the preceding unchanged migration copy.
        assertTrue(bookmarks.edit().putString("saved",state).commit())
        assertTrue(prefs.edit().putString("bookmark-migration-v1","done").putInt("seconds:"+b,29).putBoolean("english",true).commit())
        return state
    }
    private fun markerWrite(name:String,value:String) {
        val tmp=File(marker,name+".tmp")
        tmp.writeText(value)
        check(tmp.renameTo(File(marker,name))) { "Cannot publish test marker "+name }
    }
    private fun write(prefs:SharedPreferences,bookmarks:SharedPreferences,which:String)=
        if(which=="save") store(prefs,bookmarks).save(changed) else store(prefs,bookmarks).remove(a)

    private fun assertColdPayload(prefs:SharedPreferences,bookmarks:SharedPreferences,which:String) {
        val raw=JSONArray(bookmarks.getString("saved",null))
        val rows=(0 until raw.length()).mapNotNull { raw.optJSONObject(it) }
        assertTrue(rows.any { it.optString("payload")=="opaque-neighbor" })
        assertEquals("neighbor-extra",rows.single { it.optString("link")==b }.optString("extension"))
        val shelf=store(prefs,bookmarks)
        assertEquals(29,shelf.position(b))
        assertTrue(shelf.english)
        when(which) {
            "save" -> {
                assertEquals(listOf(changed,neighbor),shelf.all())
                assertEquals("selected-extra",rows.single { it.optString("link")==a }.optString("extension"))
            }
            "delete" -> {
                assertEquals(listOf(neighbor),shelf.all())
                assertFalse(rows.any { it.optString("link")==a })
            }
            else -> error("Unexpected action")
        }
    }

    /** Controlled simulation of documented in-memory-first behavior. Every other
     * Editor mutation is an explicit test error so an updated product cannot silently
     * bypass the intended boundary. The real disk is unchanged until release + commit. */
    private class GatePrefs(
        private val backing:SharedPreferences,
        private val failure:Boolean,
        private val pending:(String)->Unit,
        private val waitForRelease:()->Unit
    ):SharedPreferences by backing {
        @Volatile var memory:String?=null
            private set
        @Volatile var diskConfirmed=false
            private set
        override fun getString(key:String?,defValue:String?):String? =
            if(key=="saved" && memory!=null) memory else backing.getString(key,defValue)
        override fun edit():SharedPreferences.Editor = object:SharedPreferences.Editor {
            private var value:String?=null
            private fun unsupported():Nothing=error("Unexpected Editor path: update durability fixture before interpreting results")
            override fun putString(key:String?,value:String?):SharedPreferences.Editor {
                check(key=="saved" && value!=null)
                this.value=value
                return this
            }
            override fun putStringSet(key:String?,values:MutableSet<String>?):SharedPreferences.Editor=unsupported()
            override fun putInt(key:String?,value:Int):SharedPreferences.Editor=unsupported()
            override fun putLong(key:String?,value:Long):SharedPreferences.Editor=unsupported()
            override fun putFloat(key:String?,value:Float):SharedPreferences.Editor=unsupported()
            override fun putBoolean(key:String?,value:Boolean):SharedPreferences.Editor=unsupported()
            override fun remove(key:String?):SharedPreferences.Editor=unsupported()
            override fun clear():SharedPreferences.Editor=unsupported()
            private fun stage(method:String) {
                memory=checkNotNull(value)
                pending(method)
            }
            override fun apply() { stage("apply") /* immediate memory; intentionally held disk */ }
            override fun commit():Boolean {
                check(Looper.myLooper()!=Looper.getMainLooper()) { "A disk-confirming write must not block Android main thread" }
                stage("commit")
                // A negative disk result is NOT an in-memory rollback.
                if(failure) return false
                waitForRelease()
                diskConfirmed=backing.edit().putString("saved",checkNotNull(value)).commit()
                return diskConfirmed
            }
        }
    }

    // Run only through the controller. Writer deliberately remains alive after ack
    // in deferred mode; the controller kills this exact PID before starting reader.
    @Test fun writer() {
        guard()
        val dir=marker
        assertTrue("Fresh marker directory required",dir.mkdir())
        val prefs=disk()
        val bookmarks=target()
        assertTrue(bookmarks.all.isEmpty())
        seedCompletedMigration(prefs,bookmarks)
        markerWrite("writerPid",Process.myPid().toString())
        if(mode=="normal") {
            assertTrue(write(prefs,bookmarks,action))
            // Separate ordinary-reopen control; NOT evidence of ack-before-disk durability.
            assertTrue(prefs.edit().putBoolean("orderlyFlush",true).commit())
            markerWrite("ack","true true")
            return
        }
        val gate=GatePrefs(bookmarks,false,{ markerWrite("pending",it) },{
            val deadline=System.nanoTime()+30_000_000_000L
            while(!File(dir,"release").exists() && System.nanoTime()<deadline) Thread.sleep(20)
            check(File(dir,"release").exists()) { "Controller failed to release synchronous write" }
        })
        val accepted=write(prefs,gate,action)
        markerWrite("ack",accepted.toString()+" "+gate.diskConfirmed.toString())
        // Do not finish instrumentation or an Activity lifecycle to accidentally flush.
        // A controller that never kills us produces an explicit test failure.
        Thread.sleep(30_000)
        fail("Controller did not kill the deferred writer")
    }

    @Test fun reader() {
        guard()
        val writer=File(marker,"writerPid").readText().toInt()
        val reader=Process.myPid()
        assertNotEquals("Cold reader must be a distinct process",writer,reader)
        markerWrite("readerPid",reader.toString())
        assertTrue("Only an accepted mutation is eligible for the crash promise",File(marker,"ack").readText().startsWith("true "))
        val prefs=disk()
        if(mode=="normal") assertTrue("Ordinary flush control missing",prefs.getBoolean("orderlyFlush",false))
        assertColdPayload(prefs,target(),action)
    }

    @Test fun diskFailureReportsNoAcknowledgmentForSaveAndDelete() {
        guard()
        val outcomes=mutableListOf<Boolean>()
        for(which in listOf("save","delete")) {
            val prefs=disk(id+"_"+which)
            val bookmarks=target(id+"_"+which)
            val before=seedCompletedMigration(prefs,bookmarks)
            val gate=GatePrefs(bookmarks,true,{},{error("A failed write must not reach disk release")})
            outcomes.add(write(prefs,gate,which))
            assertNotEquals("Injected failure must exercise a changed in-memory candidate",before,gate.memory)
            assertFalse(gate.diskConfirmed)
            assertNull("Completed legacy shadow must remain absent",prefs.getString("saved",null))
            assertEquals("Failed target backing must remain prior",before,bookmarks.getString("saved",null))
            assertEquals(29,prefs.getInt("seconds:"+b,-1))
        }
        // Distinct from the backing assertion: commit(false) can leave the candidate
        // in process memory. The store must not claim durable success.
        assertEquals(listOf(false,false),outcomes)
    }
}
