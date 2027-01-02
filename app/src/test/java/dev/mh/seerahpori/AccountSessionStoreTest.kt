package dev.mh.seerahpori

import android.content.Context
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class AccountSessionStoreTest {
    private val ctx:Context get()=RuntimeEnvironment.getApplication()
    private val privateLesson=Site.ROOT+"/learn/example-course/same-lesson"
    private val publicLesson=courses.first().let { it.preview(it.samples.first()) }
    private lateinit var store:StudyStore
    @Before fun setup() {
        ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE).edit().clear().commit()
        store=StudyStore(ctx); store.resetPrivateHistory()
    }
    @After fun clearMemory() { store.resetPrivateHistory() }

    @Test fun malformedPublicPositionDoesNotPreventOpeningOrDamageNeighbour() {
        val prefs=ctx.getSharedPreferences("shelf",Context.MODE_PRIVATE)
        val ticket=store.historyTicket()
        val neighbour=courses.first().let { it.preview(it.samples[1]) }
        val key="seconds:$publicLesson"
        store.savePlaybackPosition(neighbour,26,ticket)
        prefs.edit().putString(key,"73").commit()
        assertEquals(0,StudyStore(ctx).playbackPosition(publicLesson,ticket))
        for(value in listOf(-19,Int.MAX_VALUE)) {
            prefs.edit().putInt(key,value).commit()
            assertEquals(0,StudyStore(ctx).playbackPosition(publicLesson,ticket))
        }
        store.savePlaybackPosition(publicLesson,31,ticket)
        assertEquals(31,StudyStore(ctx).playbackPosition(publicLesson,ticket))
        assertEquals(26,StudyStore(ctx).playbackPosition(neighbour,ticket))
    }

    @Test fun latePrivateRewindCannotEraseNewLearnerAndPublicRestartIsPerLesson() {
        val a=store.historyTicket()
        store.savePlaybackPosition(privateLesson,34,a)
        store.resetPrivateHistory(a)
        val b=store.historyTicket()
        store.savePlaybackPosition(privateLesson,57,b)
        store.savePlaybackPosition(privateLesson,0,a)
        val neighbour=courses.first().let { it.preview(it.samples[1]) }
        store.savePlaybackPosition(publicLesson,48,b)
        store.savePlaybackPosition(neighbour,27,b)
        store.savePlaybackPosition(publicLesson,0,b)
        val resumed=StudyStore(ctx)
        assertEquals(0,resumed.playbackPosition(privateLesson,a))
        assertEquals(57,resumed.playbackPosition(privateLesson,b))
        assertEquals(0,resumed.position(privateLesson))
        assertEquals(0,resumed.playbackPosition(publicLesson,b))
        assertEquals(27,resumed.playbackPosition(neighbour,b))
    }

    @Test fun legacyPrivateHistorySurvivesButCannotBeAttributedToEitherLearner() {
        val note=Page(privateLesson,"Device bookmark","Device-only note")
        store.save(note)
        store.visit(privateLesson,"Legacy private lesson")
        store.savePosition(privateLesson,83)
        val a=store.historyTicket()
        assertEquals(83,store.position(privateLesson))
        assertEquals("Legacy private lesson",store.recent?.title)
        assertNull(store.playbackRecent())
        assertEquals(0,store.playbackPosition(privateLesson,a))

        store.visitPlayback(privateLesson,"A lesson title",a)
        store.savePlaybackPosition(privateLesson,25,a)
        val sameSession=StudyStore(ctx)
        assertEquals(25,sameSession.playbackPosition(privateLesson,a))
        assertEquals("A lesson title",sameSession.playbackRecent()?.title)

        store.resetPrivateHistory()
        val b=store.historyTicket()
        assertFalse(store.historyIsCurrent(a))
        assertEquals(0,store.playbackPosition(privateLesson,b))
        assertNull(store.playbackRecent())
        // Delayed callbacks from A must be ignored and must not clear B.
        store.visitPlayback(privateLesson,"Late A title",a)
        store.savePlaybackPosition(privateLesson,720,a)
        store.visitPlayback(privateLesson,"B lesson title",b)
        store.savePlaybackPosition(privateLesson,16,b)
        store.resetPrivateHistory(a)
        assertEquals(16,sameSession.playbackPosition(privateLesson,b))
        assertEquals("B lesson title",sameSession.playbackRecent()?.title)
        assertEquals(83,store.position(privateLesson))
        assertEquals("Legacy private lesson",store.recent?.title)
        assertEquals(listOf(note),store.all())

        store.resetPrivateHistory(b)
        assertNull(store.playbackRecent())
        assertEquals(0,store.playbackPosition(privateLesson,store.historyTicket()))
        assertEquals(listOf(note),sameSession.all())
    }

    @Test fun publicPreviewCheckpointsPersistAcrossSignInWithoutOverwritingLegacyPrivateVisit() {
        store.visit(privateLesson,"Legacy private lesson")
        val a=store.historyTicket()
        store.visitPlayback(privateLesson,"A course",a)
        store.savePlaybackPosition(privateLesson,15,a)
        store.visitPlayback(publicLesson,"Sample lesson",a)
        store.savePlaybackPosition(publicLesson,34,a)
        assertEquals(publicLesson,store.playbackRecent()?.link)
        store.resetPrivateHistory()
        val b=store.historyTicket()
        val reloaded=StudyStore(ctx)
        assertEquals(publicLesson,reloaded.playbackRecent()?.link)
        assertEquals(34,reloaded.playbackPosition(publicLesson,b))
        assertEquals("Legacy private lesson",reloaded.recent?.title)
        assertEquals(0,reloaded.playbackPosition(privateLesson,b))
    }

    @Test fun legacyPublicPreviewRecentAndPositionRemainReadableAfterAuthBoundary() {
        store.visit(publicLesson,"Public preview")
        store.savePosition(publicLesson,47)
        store.resetPrivateHistory()
        val reloaded=StudyStore(ctx)
        assertEquals(publicLesson,reloaded.playbackRecent()?.link)
        assertEquals(47,reloaded.playbackPosition(publicLesson,reloaded.historyTicket()))
    }

    @Test fun recheckingAndSignedOutStatesCannotRenderOrAcceptStaleAccountCatalog() {
        val a=Library(LibraryState.Ready,listOf(Enrollment("Synthetic A",privateLesson,"",1,8)))
        val b=Library(LibraryState.Ready,emptyList())
        var view=DashboardSnapshot().checking()
        val old=view.generation
        view=view.finish(old,a)
        assertEquals(a,view.library)
        view=view.checking()
        val new=view.generation
        assertEquals(Library(),view.library)
        view=view.finish(old,a)
        assertEquals(Library(),view.library)
        view=view.finish(new,b)
        assertEquals(b,view.library)
        view=view.signOut()
        assertEquals(Library(LibraryState.SignedOut),view.library)
        assertEquals(view,view.finish(new,b))
        assertEquals(view,view.finish(old,a))
    }
}
