package dev.mh.seerahpori

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Synthetic current learner state only; no authenticated website traffic. */
@RunWith(AndroidJUnit4::class)
class StudentServiceDeviceTest {
    @Test fun recognizesOnlyExplicitSessionEmptyAndGuardsStaleServiceReads() {
        val doc=Jsoup.parse("""<main class="dash"><h1 class="my-courses__title">ওয়ান-টু-ওয়ান সেশন</h1>
            <p class="my-courses__subtitle">Fixture subtitle</p><section class="ses-empty">
            <h2 class="ses-empty__title">এখনো কোনো সেশন চালু হয়নি</h2>
            <p class="ses-empty__text">Fixture explanation</p><p class="ses-empty__how">Fixture how</p>
            <ul class="ses-empty__steps"><li class="ses-empty__step">First</li><li class="ses-empty__step">Second</li>
            <li class="ses-empty__step">Third</li></ul><a class="btn btn--primary" href="/courses">Browse</a>
            <a class="btn btn--outline" href="/dashboard/courses">My courses</a></section></main>""")
        assertTrue(StudentServices.parse(StudyRoutes.SESSIONS,doc) is EmptySessionAvailability)
        var fetched=false
        try {
            StudentServices.load(StudyRoutes.AFFILIATE,{false}) { fetched=true; doc }
            fail("Stale account read allowed")
        } catch(_:SignInNeeded) { }
        assertFalse(fetched)
        assertFalse(StudyRoutes.allowed(StudyRoutes.AFFILIATE+"/apply"))
        assertFalse(StudyRoutes.allowed(StudyRoutes.SESSIONS+"/book"))
        doc.select(".ses-empty").remove()
        assertEquals(UnverifiedStudentService(StudyRoutes.SESSIONS),StudentServices.parse(StudyRoutes.SESSIONS,doc))
    }
}
