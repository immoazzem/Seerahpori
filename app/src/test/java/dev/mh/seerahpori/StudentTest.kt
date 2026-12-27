package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

// Synthetic fixtures following the provider's rendered class names. No account material.
internal val fakeFirst=Site.ROOT+"/learn/course-a/unit-1"
internal fun testBook():Syllabus {
    var number=0
    val html=buildString {
        append("<nav class='learn-outline'>")
        listOf(1,3,4,8,3,24,4,7,8).forEachIndexed { chapter,n ->
            append("<details class='learn-outline__module'><summary><span class='learn-outline__title'>Module "+(chapter+1)+"</span></summary>")
            repeat(n) { i ->
                number++
                val status=when(number){1->"is-done";2->"is-current";else->""}
                append("<a class='learn-outline__lesson "+status+"' href='/learn/course-a/unit-"+number+"'>")
                append("<span class='learn-outline__no'>ক্লাস "+(chapter+1).bangla()+"."+(i+1).bangla()+"</span>")
                append("<span class='learn-outline__name'>Lesson "+number+"</span></a>")
            }
            append("</details>")
        }
        append("</nav>")
    }
    return Student.outline(Jsoup.parse(html),fakeFirst)
}
class StudentTest {
    @Test fun courseCardReadsBanglaAndRejectsPublicOffers() {
        val html="""<main class="dash"><article class="my-course is-active">
          <h3 class="my-course__title"><a href="/learn/course-a/unit-1">Example</a></h3>
          <div class="my-course__progress-row"><span>২/৫০ ক্লাস সম্পন্ন</span><strong>৪%</strong></div>
          <p class="my-course__next"><span>পরের ক্লাস ৩.১: </span>New topic</p>
          <a class="my-course__cta" href="/learn/course-a/unit-3">Continue</a></article>
          <section class="locked"><a href="/courses/other">Other</a></section></main>"""
        val course=Student.enrollments(Jsoup.parse(html)).single()
        assertEquals(2,course.done)
        assertEquals(50,course.total)
        assertEquals("New topic",course.next)
        assertEquals(Site.ROOT+"/learn/course-a/unit-3",course.resume)
    }
    @Test fun parsesAllCollapsedModulesAndMovesAcrossThem() {
        val book=testBook()
        assertEquals(9,book.sections.size)
        assertEquals(62,book.all.size)
        assertTrue(book.all.first().done)
        assertEquals("২.১",book.neighbor(fakeFirst,1)?.number)
        assertNull(book.neighbor(fakeFirst,-1))
        assertNull(book.neighbor(book.all.last().link,1))
        assertEquals(book.all[2],book.search("২.২").single().lessons.single())
        assertEquals(book.search("2.2"),book.search("২.২"))
        assertTrue(book.search("absent").isEmpty())
        assertEquals("Lesson 60",book.search("Lesson 60").single().lessons.single().name)
    }
    @Test fun limitsLessonNavigationAndDropsQueries() {
        assertEquals(fakeFirst,Student.lesson("/learn/course-a/unit-1?session=unused"))
        listOf("https://example.com/learn/course-a/unit-1","//www.seerahpori.com/learn/x/y",
            "/learn/a/../x","/learn/a/%2f","/dashboard/account","/learn/a","http://www.seerahpori.com/learn/x/y").forEach {
            assertNull(Student.lesson(it))
        }
        assertFalse(Student.isMedia(Site.CATALOG))
        assertTrue(Student.isMedia(fakeFirst))
        assertFalse(Student.isMedia(fakeFirst+"?unsafe=1"))
        assertFalse(Student.isMedia(Site.ROOT+"/courses/a/preview/unknown"))
    }
    @Test fun previewIsNeverPresentedAsPurchased() {
        assertEquals(5,Student.free(courses.first(),true).all.size)
        assertNull(Student.preview(fakeFirst))
        // A generic heading cannot establish that an account has no courses.
        assertTrue(runCatching { Student.enrollments(Jsoup.parse("<main><div class='my-courses__head'></div></main>")) }.isFailure)
    }
    @Test(expected=SignInNeeded::class) fun signInIsNotAnEmptyLibrary() {
        Student.enrollments(Jsoup.parse("<h2 id='login-page-title'>Login</h2>"))
    }
    @Test(expected=IllegalStateException::class) fun changedLayoutIsNotReportedAsEmpty() {
        Student.enrollments(Jsoup.parse("<main>Loading</main>"))
    }
}
