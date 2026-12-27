package dev.mh.seerahpori

import org.junit.Assert.*
import org.junit.Test

class EnrollmentEvidenceTest {
    private val f=EnrollmentHomeFixture
    @Test fun sharedServiceHeadingIsNotEvidenceOfZeroCourses() {
        for(content in listOf(f.heading,f.otherHeading,"<section class='dash__courses'></section>"))
            assertTrue("A shared heading/dashboard shell is not a course list",runCatching {
                Student.enrollments(f.doc(content))
            }.isFailure)
    }
    @Test fun onlyDedicatedCourseListCanConfirmZero() {
        assertTrue(Student.enrollments(f.doc(f.heading+f.zero)).isEmpty())
        assertTrue("A dashboard summary cannot certify an empty full library",runCatching {
            Student.enrollments(f.doc(f.heading+f.zero,Site.DASHBOARD))
        }.isFailure)
    }
    @Test fun unrelatedHiddenOrProvisionalNoticeIsNotAnEmptyEnrollment() {
        listOf(f.otherHeading+f.zero,f.heading+"<div hidden>"+f.zero+"</div>",
            f.heading+"<section class='my-courses__empty'>Loading courses…</section>",
            f.heading+"<aside>"+f.zero+"</aside>",
            f.heading+f.zero+f.zero,
            f.heading+f.zero+"<article class='my-course'></article>").forEachIndexed { i,content ->
                assertTrue("Ambiguous enrollment evidence #"+i,runCatching {Student.enrollments(f.doc(content))}.isFailure)
            }
    }
    @Test fun ambiguousIdentityAndHiddenStatementNeverBecomeAuthoritative() {
        val empty="<section class='my-courses__empty'>"
        val missing=listOf(
            f.heading+empty+"<p hidden>কোনো কোর্স নেই।</p></section>",
            f.heading+empty+"<p aria-hidden='true'>কোনো কোর্স নেই।</p></section>",
            f.heading+empty+"<button>কোনো কোর্স নেই।</button></section>",
            f.heading+f.heading+f.zero,
            f.heading+f.zero+"<section aria-label='Course filters'>Filtered courses</section>",
            f.heading+f.zero+"Still checking courses",
            f.heading.replace("</header>","<span>Filtered list</span></header>")+f.zero,
            f.heading+f.zero+"<li class='my-course'>Unrecognized existing row</li>",
            "<div aria-busy='true'>"+f.heading+f.zero+"</div>",
            "<header class='my-courses__head'><h1 style='display:none'>আমার কোর্স</h1></header>"+f.zero
        )
        for(content in missing) assertTrue(runCatching {Student.enrollments(f.doc(content))}.isFailure)
        assertTrue(runCatching {Student.enrollments(org.jsoup.Jsoup.parse(
            "<main class='dash'>"+f.heading+f.zero+"</main><main class='dash'>Other region</main>",Student.MINE))}.isFailure)
    }
    @Test fun dashboardFallbackCannotReconfirmEmptyEvenWithAStalePrimaryLocation() {
        val paths=mutableListOf<String>()
        val result=Student.library { url ->
            paths.add(url)
            if(url==Student.MINE) f.doc(f.heading) else f.doc(f.heading+f.zero,Student.MINE)
        }
        assertEquals(LibraryState.Unavailable,result.status)
        assertTrue(result.courses.isEmpty())
        assertEquals(listOf(Student.MINE,Site.DASHBOARD),paths)
    }
    @Test fun loginResponseStopsAtPrimaryEvenAlongsideAnEmptyNotice() {
        val paths=mutableListOf<String>()
        val result=Student.library { url ->
            paths.add(url)
            f.doc("<h2 id='login-page-title'>Synthetic sign-in boundary</h2>"+f.heading+f.zero,url)
        }
        assertEquals(LibraryState.SignedOut,result.status)
        assertTrue(result.courses.isEmpty())
        assertEquals(listOf(Student.MINE),paths)
    }
    @Test fun noCoursesInAViewIsNotANoEnrollmentsStatement() {
        assertTrue("A generic no-items label is not a whole-account assertion",
            runCatching {Student.enrollments(f.doc(f.heading+f.generic))}.isFailure)
    }
    @Test fun aFilterContextNeverCertifiesWholeAccountAbsenceEvenWithAnAffirmativeSentence() {
        fun scoped(attr:String)=f.doc(f.heading+f.zero.replace("<section ","<section "+attr+" "))
        val docs=listOf(f.doc(f.completedTab),scoped("role='tabpanel'"),scoped("aria-label='Completed courses'"),
            scoped("aria-labelledby='selected-course-filter'"),
            org.jsoup.Jsoup.parse("<main class='dash' aria-label='Completed courses'>"+f.heading+f.zero+"</main>",Student.MINE),
            org.jsoup.Jsoup.parse("<div role='tabpanel'><main class='dash'>"+f.heading+f.zero+"</main></div>",Student.MINE),
            org.jsoup.Jsoup.parse("<button aria-pressed='true' aria-controls='course-panel'>Completed</button>"+
                "<main class='dash' id='course-panel'>"+f.heading+f.zero+"</main>",Student.MINE))
        for(doc in docs) assertTrue("Filtered course state is not a full-library result",
            runCatching {Student.enrollments(doc)}.isFailure)
    }
}
