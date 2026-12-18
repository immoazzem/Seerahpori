package dev.mh.seerahpori

import org.junit.Assert.*
import org.junit.Test

class PolicyTest {
    @Test fun allTwentySamplesUseOfficialPages() {
        val pages = courses.flatMap { course -> course.samples.map(course::preview) }
        assertEquals(20, pages.toSet().size)
        pages.forEach {
            assertTrue(Site.trusted(it))
            assertEquals(it, Site.studyLink(it))
            assertFalse(localizedTitle(it,true).isNullOrBlank())
            assertFalse(localizedTitle(it,false).isNullOrBlank())
        }
    }
    @Test fun restrictTopLevelToOfficialHttps() {
        assertTrue(Site.trusted("https://seerahpori.com:443/"))
        assertTrue(Site.trusted(Site.DASHBOARD))
        assertTrue(Site.login(Site.ROOT + "/login?next=%2Fdashboard"))
        listOf(null,"","http://seerahpori.com","https://seerahpori.com.example.org/","https://seerahpori.com@invalid.test/",
            "https://user@www.seerahpori.com/","https://www.seerahpori.com:8800/","file:///","javascript:void(0)",
            "data:text/html,hello", "https://other.org\\@www.seerahpori.com","//seerahpori.com","https://seerahpori.com /")
            .forEach { assertFalse(it,Site.trusted(it)) }
    }
    @Test fun neverStoreLoginsOrCheckoutRoutes() {
        listOf("/login?next=/courses/test","/courses/title/checkout","/dashboard/profile","/dashboard",
            "/courses/a/../login","/dashboard/account/123","/auth/callback?code=test","/courses/start/%2E%2E/login",
            "/courses/abc/verify","/dashboard/orders/history").forEach { assertNull(it,Site.studyLink(Site.ROOT+it)) }
    }
    @Test fun keepOnlyStableLessonIdentifiers() {
        val base = Site.DASHBOARD + "/courses/abc"
        assertEquals(base+"?lesson=abc-01",Site.studyLink(base+"?source=ref&lesson=abc-01&token=x#other"))
        assertEquals(base,Site.studyLink(base+"?token=123&lesson=/outside"))
        assertEquals(base,Site.studyLink(base+"#code=123"))
        assertNull(Site.studyLink("https://example.org/courses/abc"))
    }
}
