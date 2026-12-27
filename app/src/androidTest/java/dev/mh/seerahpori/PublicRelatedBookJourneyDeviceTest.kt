package dev.mh.seerahpori

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PublicRelatedBookJourneyDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun guestFollowsRelatedDetailThenReturnsToSamePageAndSearch() {
        val inst=InstrumentationRegistry.getInstrumentation()
        fun report(message:String)=inst.sendStatus(2,Bundle().apply {putString("stream",message+"\n")})
        var stage="initial"
        try {
            ui.checkPublicRelatedBookJourney { current ->
                stage=current;report("Related book fixture: "+current)
            }
        } catch(problem:Throwable) {
            report("Related book fixture failed at "+stage+" / "+problem.javaClass.simpleName)
            // Only bounded framework/test frames from the relevant threads of this invented fixture.
            val testThread=Thread.currentThread()
            for((thread,frames) in Thread.getAllStackTraces()) {
                if(thread!=testThread && thread!=android.os.Looper.getMainLooper().thread) continue
                val kept=frames.filter {it.className.startsWith("androidx.compose.") ||
                    it.className.startsWith("dev.mh.seerahpori.PublicRelatedBook")}.take(12)
                report("Related fixture thread "+thread.id+" ("+thread.name+") "+kept.joinToString(" | "))
            }
            throw problem
        }
    }
}
