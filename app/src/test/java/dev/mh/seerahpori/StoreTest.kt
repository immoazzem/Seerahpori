package dev.mh.seerahpori

import android.content.Context
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StoreTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val sample = courses.first().let { it.preview(it.samples.first()) }
    @Before fun clear() {
        context.getSharedPreferences("shelf",Context.MODE_PRIVATE).edit().clear().commit()
    }
    @Test fun addEditReopenAndRemove() {
        val store = StudyStore(context)
        store.save(Page(sample,"My study", "one"))
        store.save(Page(sample+"?ref=home","My study","নিজের নোট"))
        store.save(Page("https://other.org/courses/test","Ignore"))
        val copy = StudyStore(context)
        assertEquals(listOf(Page(sample,"My study","নিজের নোট")),copy.all())
        copy.remove(sample)
        assertTrue(store.all().isEmpty())
    }
    @Test fun clearingRecentKeepsBookmarks() {
        val store = StudyStore(context)
        store.english = true
        store.save(Page(sample,"test"))
        store.visit(sample+"?token=secret","Title")
        store.visit(Site.ROOT+"/login?code=example","Login")
        assertEquals(Page(sample,"Introduction"),store.recent)
        store.clearRecent()
        assertNull(store.recent)
        assertEquals(1,store.all().size)
        assertTrue(StudyStore(context).english)
    }
}
