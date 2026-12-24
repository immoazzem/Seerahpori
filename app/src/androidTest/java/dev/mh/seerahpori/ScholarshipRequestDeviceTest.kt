package dev.mh.seerahpori

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScholarshipRequestDeviceTest {
    @Test fun explicitEmptyDoesNotAuthorizeAnApplicationOrAnUnknownPrivateState() {
        val url=StudyRoutes.SCHOLARSHIP_REQUESTS
        val doc=Jsoup.parse("""<main class="dash"><header class="my-courses__head"><div>
            <h1 class="my-courses__title">স্কলারশিপ</h1><p class="my-courses__subtitle">আপনার স্কলারশিপের আবেদন আর তার অবস্থা।</p>
            </div><a class="btn btn--primary" href="/scholarship?tab=apply">নতুন আবেদন</a></header>
            <p class="my-books__none">আপনি এখনো কোনো স্কলারশিপের জন্য আবেদন করেননি।</p></main>""")
        assertEquals(NoScholarshipRequests,StudentServices.load(url,{true}) { doc })
        assertFalse(StudyRoutes.allowed(Site.SCHOLARSHIP_APPLY))
        assertFalse(StudentServices.allowed(url+"/submit"))
        doc.selectFirst("main")!!.append("<div data-state='fixture'>Synthetic new application state</div>")
        assertEquals(UnverifiedStudentService(url),StudentServices.parse(url,doc))
        var reads=0
        assertThrows(SignInNeeded::class.java) { StudentServices.load(url,{false}) { reads++;doc } }
        assertEquals(0,reads)
    }
}
