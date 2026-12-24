package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.InterruptedIOException

class StudyPagesTest {
    private val read = "/dashboard/books/example-book"
    private val view = "https://drive.google.com/file/d/sample-doc/view"
    private val download = "https://drive.google.com/uc?export=download&id=sample-doc"
    private val board = "/dashboard/leaderboard?course=course-a&period=six"

    @Test fun distinctEntitlementsOnly() {
        val item="""<li class="shelf__item"><h3 class="shelf__title">Moon</h3>
            <p class="shelf__course">Example Author</p><p class="shelf__via">Course A</p>
            <a class="shelf__read" href="$read">Read</a></li>"""
        val doc=Jsoup.parse("<main class='dash'><header class='my-courses__head'><h1>আমার বই</h1></header><h2 class='my-books__heading'>ই-বুক</h2><ul class='shelf'>"+item+item+item.replace(read,"https://outside.invalid"+read)+
            """</ul><a href="/books/offered">Buy</a><li class="free-book">Free</li></main>""")
        assertEquals(StudyBook(Site.ROOT+read,"Moon","Example Author","Course A"),StudyPages.books(doc).single())
    }

    @Test fun emptyShelfAndUnknownMarkupDiffer() {
        assertTrue(StudyPages.books(Jsoup.parse("<main class=dash><header class=my-courses__head><h1>আমার বই</h1></header><h2 class=my-books__heading>ই-বুক</h2><p class=my-books__none>Empty</p></main>")).isEmpty())
        assertThrows(IllegalStateException::class.java) { StudyPages.books(Jsoup.parse("login")) }
        assertThrows(IllegalStateException::class.java) { StudyPages.books(Jsoup.parse("<li class=shelf__item>Broken</li>")) }
    }

    @Test fun sessionRequestsStayWithinReadOnlyPaths() {
        listOf(read,board,"/dashboard/books","/dashboard/profile","/dashboard/quizzes").forEach { assertTrue(StudyRoutes.allowed(Site.ROOT+it)) }
        listOf("https://someone.invalid"+read, "http://www.seerahpori.com"+read, "//www.seerahpori.com"+read,
            Site.ROOT+read+"?next=other",Site.ROOT+read+"/checkout",Site.ROOT+read+"/../admin",
            Site.ROOT+board+"&login=other",Site.ROOT+board.replace("six","other"),Site.ROOT+"/dashboard/gift",
            Site.ROOT+"/dashboard/books/%2e%2e").forEach { assertFalse(it,StudyRoutes.allowed(it)) }
        assertNull(StudyRoutes.book("//example.invalid"+read))
        assertNull(StudyRoutes.ranking(Site.ROOT+"@example.invalid"+board))
    }

    @Test fun readerRespectsAvailableActions() {
        val page="""<h1 class=reader__title>My book</h1><a class=reader__tool href="$view">Open</a>
            <a class=reader__tool href="$download">Download</a><button class=reader__tool aria-label="Print">P</button>"""
        val result=StudyDocuments.reader(Jsoup.parse(page))
        assertEquals(StudyDocument("My book",view,download,true),result)
        val restricted=StudyDocuments.reader(Jsoup.parse(page.replace(download,"https://other.invalid/blocked")))
        assertNull(restricted.download)
        assertFalse(restricted.print)
        assertNull(StudyDocuments.reader(Jsoup.parse(page.replace(download,download+"2"))).download)
    }

    @Test fun resourceScopeDoesNotIncludeTheVideo() {
        val item="""<li class=learn-resource><a class=learn-resource__title href="$view">Lesson PDF</a>
            <a class="learn-resource__download" href="$download">Download</a></li>"""
        val media="""<iframe src="https://iframe.mediadelivery.net/embed/1/abc"></iframe>"""
        assertTrue(StudyDocuments.resources(Jsoup.parse(media)).isEmpty())
        assertEquals(StudyDocument("Lesson PDF",view,download),
            StudyDocuments.resources(Jsoup.parse(media+item+item)).single())
        assertTrue(StudyDocuments.resources(Jsoup.parse(item.replace("drive.google.com","outside.invalid"))).isEmpty())
    }

    @Test fun validateEveryRedirect() {
        assertTrue(StudyDocuments.downloadTarget(download))
        assertTrue(StudyDocuments.downloadTarget("https://drive.usercontent.google.com/download?id=sample-doc"))
        listOf("http://drive.google.com/uc?export=download&id=sample-doc",download+"&id=second",
            "https://other.invalid/"+download,"https://accounts.google.com/login","https://drive.google.com:81/uc",
            "https://drive.usercontent.google.com.outside.invalid/download","https://foo@drive.usercontent.google.com/download",
            "file:///etc/hosts",view,download.replace("download","view")).forEach { assertFalse(it,StudyDocuments.downloadTarget(it)) }
    }

    @Test fun rejectHtmlOversizeOrCancelledTransfers() {
        val source="%PDF-test".toByteArray()
        val out=ByteArrayOutputStream()
        PdfTransfer.copyPdf(source.inputStream(),out,source.size){}
        assertArrayEquals(source,out.toByteArray())
        assertThrows(IllegalArgumentException::class.java) {
            PdfTransfer.copyPdf("<html>login".byteInputStream(),out,300){}
        }
        assertThrows(IllegalArgumentException::class.java) { PdfTransfer.copyPdf(source.inputStream(),out,7){} }
        assertThrows(InterruptedIOException::class.java) {
            PdfTransfer.copyPdf(source.inputStream(),out,300){ throw InterruptedIOException() }
        }
    }

    @Test fun quizResultsLinkOnlyToLessons() {
        val quiz="""<section class=mq><h2 class=mq-head__title>Overview</h2><a class=mq-head__lb href="$board">Rank</a>
        <dl class=mq-stats><div><dt>Score</dt><dd>7/10</dd></div></dl>
        <a class=mq-item href="/learn/course-a/unit-1"><span class=mq-item__title>Lesson</span><span class=mq-item__no>২.৩</span></a>
        <a class=mq-item href="/logout"><span class=mq-item__title>Other</span></a></section>"""
        val group=StudyPages.quizzes(Jsoup.parse(quiz)).single()
        assertEquals(listOf("Score" to "7/10"),group.stats)
        assertEquals(Site.ROOT+board,group.ranks)
        assertEquals(fakeFirst,group.entries.single().url)
        assertEquals("2.3",group.entries.single().number.western())
    }

    @Test fun rankingSortsPodiumAndLimitsPeriods() {
        val rows=listOf(2,1,3).joinToString("") {
            """<li class="lb-podium__spot lb-podium__spot--$it"><span class=lb-podium__name>Student $it</span></li>"""
        }
        val result=StudyPages.ranking(Jsoup.parse("""<div class=lb><a class=lb-tab href="$board">Six months</a>
           <a class=lb-tab href="/untrusted">Ignore</a><ol>$rows</ol><li class=lb-row>
           <span class=lb-row__rank>৪</span><span class=lb-row__name>Student 4</span></li></div>"""))
        assertEquals(listOf("1","2","3","৪"),result.rows.map { it.place })
        assertEquals("Six months",result.tabs.single().first)
    }

    @Test fun profileRespectsLockedIdentifier() {
        val doc=Jsoup.parse("""<h1 class=profile-hero__name>Student</h1><div class="profile-row is-locked">
            <span class=profile-row__label>Email<span>Sign-in</span></span><span class=profile-row__value>learner@example.invalid</span></div>""")
        assertEquals(ProfileField("Email","learner@example.invalid",true),StudyPages.profile(doc).fields.single())
        assertThrows(IllegalStateException::class.java) { StudyPages.profile(Jsoup.parse("Authentication required")) }
    }

    @Test fun publicPreviewsRetainTheirCurriculumNumber() {
        assertEquals("2.7",Student.free(courses[1],true).all.first().number)
        assertEquals("২.৭",Student.free(courses[1],false).all.first().number)
        assertEquals(20,courses.flatMap { it.samples }.distinctBy { it.id }.size)
        courses.forEach { c ->
            val preview=Student.free(c,false)
            c.samples.forEach { s -> assertEquals(c.preview(s),preview.all.single { it.number.western()==s.number }.link) }
        }
    }

    @Test fun dashboardOnlyRecognizesExplicitCourseInvites() {
        val block="""<div class=join-now__course><span class=join-now__title>Study</span>
            <a class=join-now__btn--wa href="https://chat.whatsapp.com/exampleGroup">Join</a></div>"""
        val groups=StudyPages.groups(Jsoup.parse(block+block.replace("chat.whatsapp.com","other.invalid")))
        assertEquals("Study",groups.single().title)
    }
}
