package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicCardSummaryParserTest {
    internal fun parsed(body:String): PublicCourse {
        val html="""<main><section class="courses"><article class="course-card"><div class="course-card__body">
            <h2 class="course-card__title"><a href="/courses/sample">A course</a></h2>
            $body<span class="course-card__final">৳৫০০</span>
            </div></article></section></main>"""
        return PublicCourses.list(Jsoup.parse(html,Site.CATALOG)).single()
    }
    @Test fun onlyChangingOrWithdrawingThePublisherDescriptionChangesTheSameCard() {
        val first=parsed("""<p class="course-card__desc">First published description.</p>""")
        val revised=parsed("""<p class="course-card__desc">Revised published description.</p>""")
        val withdrawn=parsed("")
        assertEquals(first.url,revised.url)
        assertEquals(first.price,withdrawn.price)
        assertNotEquals("Catalog discarded the publisher's revision",first,revised)
        assertNotEquals("Withdrawal must remove the previous description",revised,withdrawn)
    }
}
