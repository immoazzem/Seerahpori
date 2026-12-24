package dev.mh.seerahpori

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Branch-only live smoke: anonymous HTTPS GET of the public homepage, no login or submissions. */
@RunWith(AndroidJUnit4::class)
class PublicLearningDeviceTest {
    @Test fun readsCurrentPublicHomepageOnAndroid() {
        val guide = PublicLearning.fetch()
        assertTrue("Published introduction missing", guide.title.isNotBlank() && guide.lead.isNotBlank())
        assertTrue("Published teaching method missing", guide.method.points.isNotEmpty())
        assertTrue("Published vision missing", guide.vision.body.isNotBlank())
        assertTrue("Unknown destination", guide.actions.all { it.second in setOf(Site.CATALOG,Site.QUIZ) })
        // A changing statistic, an offer, an individual name or a review is never baked into the assertion.
    }
}
