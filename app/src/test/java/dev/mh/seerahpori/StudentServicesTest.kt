package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class StudentServicesTest {
    // Invented labels/text only; no live affiliate accounts, commission data or real slots.
    private val affiliate="""<main class="dash"><section class="aff-hero">
        <h1 class="aff-hero__title">Synthetic program introduction</h1>
        <p class="aff-hero__lead">Fixture lead</p><p class="aff-hero__note">Fixture note</p>
        <a class="btn aff-hero__cta" href="/dashboard/affiliate/apply">Apply</a></section>
        <section class="aff-section"><h2 class="aff-section__title">কীভাবে কাজ করে</h2>
        <ol class="aff-steps"><li class="aff-step"><span class="aff-step__no">1</span><span class="aff-step__text">Fixture step</span></li></ol></section>
        <section class="aff-section"><h2 class="aff-section__title">যেগুলো শেয়ার করে আয় করবেন</h2><p class="aff-section__hint">Fixture product hint</p>
        <ul class="aff-earn"><li class="aff-earn__item"><span class="aff-product__kind">Fixture kind</span>
        <span class="aff-earn__title">Fixture product</span><span class="aff-earn__amount">Fixture commission</span></li></ul></section>
        <section class="aff-section"><h2 class="aff-section__title">সাধারণ প্রশ্ন</h2><div class="aff-faq"><details class="aff-faq__item">
        <summary>Fixture question?</summary><p>Fixture answer.</p></details></div>
        <a class="btn btn--primary aff-apply" href="/dashboard/affiliate/apply">Apply</a></section></main>"""
    private val sessions="""<main class="dash"><header><h1 class="my-courses__title">ওয়ান-টু-ওয়ান সেশন</h1>
        <p class="my-courses__subtitle">Synthetic session subtitle</p></header>
        <section class="ses-empty"><h2 class="ses-empty__title">এখনো কোনো সেশন চালু হয়নি</h2>
        <p class="ses-empty__text">Synthetic empty explanation</p><p class="ses-empty__how">Fixture how</p>
        <ul class="ses-empty__steps"><li class="ses-empty__step">Course step</li>
        <li class="ses-empty__step">Time step</li><li class="ses-empty__step">Join step</li></ul>
        <a class="btn btn--primary" href="/courses">Browse</a><a class="btn btn--outline" href="/dashboard/courses">My courses</a></section></main>"""

    @Test fun introductionKeepsPublishedInformationWithoutApplicationOrReferralRoutes() {
        val extra=affiliate.replace("Fixture product</span>","Fixture product</span><a href='https://example.invalid/ref/fixture-id'>External referral</a>")
        val result=StudentServices.parse(StudyRoutes.AFFILIATE,Jsoup.parse(extra)) as AffiliateIntroduction
        assertEquals("Fixture commission",result.products.single().displayedCommission)
        assertEquals("Fixture step",result.steps.single().text)
        assertEquals("Fixture answer.",result.questions.single().answer)
        assertTrue(result.applicationAdvertised)
        assertFalse(result.toString().contains("fixture-id"))
        assertFalse(result.toString().contains("/affiliate/apply"))
    }
    @Test fun changedApplyActionsNeverBecomeKnownEligibilityOrApplicationState() {
        val fake=affiliate.replace("/dashboard/affiliate/apply","/dashboard/affiliate/apply?other=fixture")
        val result=StudentServices.parse(StudyRoutes.AFFILIATE,Jsoup.parse(fake)) as AffiliateIntroduction
        assertFalse(result.applicationAdvertised)
        val unknown=StudentServices.parse(StudyRoutes.AFFILIATE,Jsoup.parse("<main class='dash'><h1>Unmapped status fixture</h1></main>"))
        assertEquals(UnverifiedStudentService(StudyRoutes.AFFILIATE),unknown)
    }
    @Test fun onlyTheObservedExplicitEmptySessionAndAllowedCourseLinksAreAccepted() {
        val result=StudentServices.parse(StudyRoutes.SESSIONS,Jsoup.parse(sessions)) as EmptySessionAvailability
        assertEquals("Synthetic empty explanation",result.explanation)
        assertEquals(listOf("Course step","Time step","Join step"),result.steps)
        assertTrue(result.browseCourses);assertTrue(result.myCourses)
        listOf(sessions.replace("এখনো কোনো সেশন চালু হয়নি","Unmapped populated title"),
            sessions.replace("/dashboard/courses","/dashboard/sessions/book"),
            sessions.replace("</main>","<form><button>Fixture booking</button></form></main>"),
            sessions.replace("Join step</li>","Join step</li><li class='ses-empty__step'>Additional state</li>")
        ).forEach {
            assertEquals(UnverifiedStudentService(StudyRoutes.SESSIONS),StudentServices.parse(StudyRoutes.SESSIONS,Jsoup.parse(it)))
        }
        assertEquals(UnverifiedStudentService(StudyRoutes.SESSIONS),
            StudentServices.parse(StudyRoutes.SESSIONS,Jsoup.parse("<main class='dash'><h1>Unknown availability</h1></main>")))
    }
    @Test fun loginAndUnsupportedPageNeverInventAvailability() {
        listOf(StudyRoutes.AFFILIATE,StudyRoutes.SESSIONS).forEach { route ->
            assertThrows(SignInNeeded::class.java) { StudentServices.parse(route,Jsoup.parse("<h1 id='login-page-title'>Sign in</h1>")) }
            assertThrows(IllegalStateException::class.java) { StudentServices.parse(route,Jsoup.parse("<main>Unrecognized page</main>")) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            StudentServices.parse(StudyRoutes.AFFILIATE+"/apply",Jsoup.parse(affiliate))
        }
    }
    @Test fun stalePrivateReadCannotFetchOrReturnAnotherAccountServiceSnapshot() {
        var calls=0
        assertThrows(SignInNeeded::class.java) {
            StudentServices.load(StudyRoutes.AFFILIATE,{false}) { calls++;Jsoup.parse(affiliate) }
        }
        assertEquals(0,calls)
        var current=true
        assertThrows(SignInNeeded::class.java) {
            StudentServices.load(StudyRoutes.SESSIONS,{current}) { url ->
                assertEquals(StudyRoutes.SESSIONS,url);calls++;current=false;Jsoup.parse(sessions)
            }
        }
        assertEquals(1,calls)
        current=true
        assertTrue(StudentServices.load(StudyRoutes.SESSIONS,{current}) {Jsoup.parse(sessions)} is EmptySessionAvailability)
    }
}
