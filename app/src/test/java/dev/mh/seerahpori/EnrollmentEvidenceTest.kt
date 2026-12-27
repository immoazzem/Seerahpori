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
}
