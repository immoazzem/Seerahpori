package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicCourseCategoryEmptyTest {
    private val route=Site.CATALOG+"?category=category-a1b2c3"
    @Test fun selectedPublishedZeroIsAnEmptyCategoryNotALoadFailure() {
        val d=Jsoup.parse("""<main><section class="courses"><nav class="course-filters">
            <a class="course-filter" href="/courses">All<span class="course-filter__count">৩</span></a>
            <a class="course-filter is-active" aria-current="page" href="/courses?category=category-a1b2c3">Sample<span class="course-filter__count">০</span></a>
            </nav></section></main>""", route)
        assertEquals(emptyList<PublicCourse>(),PublicCourses.list(d))
    }
}
