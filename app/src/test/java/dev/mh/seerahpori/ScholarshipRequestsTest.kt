package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class ScholarshipRequestsTest {
    private val route=Site.ROOT+"/dashboard/scholarship"
    private fun page()=Jsoup.parse("""<main class="dash"><header class="my-courses__head"><div>
        <h1 class="my-courses__title">স্কলারশিপ</h1>
        <p class="my-courses__subtitle">আপনার স্কলারশিপের আবেদন আর তার অবস্থা।</p></div>
        <a class="btn btn--primary" href="/scholarship?tab=apply">নতুন আবেদন</a></header>
        <p class="my-books__none">আপনি এখনো কোনো স্কলারশিপের জন্য আবেদন করেননি।</p></main>""")

    @Test fun onlyTheExactPrivateScholarshipLandingMayBeFetched() {
        assertTrue("The exact status landing is not native yet",StudyRoutes.allowed(route))
        assertTrue(StudentServices.allowed(route))
        listOf(route+"/apply",route+"?tab=apply",route+"#apply",route+"/fixture",
            route.replace("https:","http:"),"https://example.invalid/dashboard/scholarship",
            Site.SCHOLARSHIP,Site.SCHOLARSHIP_APPLY).forEach {
            assertFalse(StudentServices.allowed(it));assertFalse(StudyRoutes.allowed(it))
        }
    }

    @Test fun observedEmptyIsNotInferredFromAbsenceAndNeverStartsAnApplication() {
        val parsed=StudentServices.parse(route,page())
        assertEquals(NoScholarshipRequests,parsed)
        assertEquals(route,parsed.url)
        val unknown=UnverifiedStudentService(route)
        val withoutEmpty=page().also { it.select("p.my-books__none").remove() }
        val misleading=page().also { it.selectFirst("p.my-books__none")!!.text("Synthetic application status") }
        val mixed=page().also { it.selectFirst("main")!!.append("<ul><li>Private fixture status</li></ul>") }
        val extraForm=page().also { it.selectFirst("main")!!.append("<form><button>Fixture apply</button></form>") }
        val nested=page().also { val p=it.selectFirst("p.my-books__none")!!; p.wrap("<aside></aside>") }
        val alteredLink=page().also { it.select("header a").attr("href","/scholarship?token=fixture") }
        val giveInstead=page().also { it.select("header a").attr("href","/scholarship") }
        val secondAction=page().also { it.selectFirst("header")!!.append("<a href='/unused'>Unverified</a>") }
        val duplicateEmpty=page().also { it.selectFirst("main")!!.append(it.selectFirst("p.my-books__none")!!.outerHtml()) }
        val misleadingTitle=page().also { it.selectFirst("h1")!!.text("Fixture bookshelf") }
        for(doc in listOf(withoutEmpty,misleading,mixed,extraForm,nested,alteredLink,giveInstead,secondAction,duplicateEmpty,misleadingTitle)) {
            assertEquals(unknown,StudentServices.parse(route,doc))
        }
        assertThrows(SignInNeeded::class.java) {
            StudentServices.parse(route,Jsoup.parse("<h1 id='login-page-title'>Sign in</h1>"))
        }
    }

    @Test fun templateOrContradictoryHeaderCannotMasqueradeAsAnEmptyAccount() {
        val hidden=page().also { it.select("p.my-books__none").attr("hidden","") }
        val ariaHidden=page().also { it.select("main").attr("aria-hidden","true") }
        val contradictoryHeader=page().also { it.selectFirst("header")!!.appendText("Synthetic unknown state") }
        val contradictoryTitleGroup=page().also { it.selectFirst("header div")!!.appendText("Synthetic request status") }
        for(doc in listOf(hidden,ariaHidden,contradictoryHeader,contradictoryTitleGroup)) {
            assertEquals(UnverifiedStudentService(route),StudentServices.parse(route,doc))
        }
    }

    @Test fun staleScholarshipRequestsDoNotFetchOrEscapeIntoAnotherAccount() {
        var reads=0
        assertThrows(SignInNeeded::class.java) {
            StudentServices.load(route,{false}) { reads++;page() }
        }
        assertEquals(0,reads)
        var same=true
        assertThrows(SignInNeeded::class.java) {
            StudentServices.load(route,{same}) { url->
                assertEquals(route,url);reads++;same=false;page()
            }
        }
        assertEquals(1,reads)
    }
}
