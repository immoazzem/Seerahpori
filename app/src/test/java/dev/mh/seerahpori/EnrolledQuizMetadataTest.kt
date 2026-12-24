package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.Assert.*
import org.junit.Test

class EnrolledQuizMetadataTest {
    @Test fun unrecognizedEmptyShellIsNotAnEmptyEnrolledQuizList() {
        assertThrows(IllegalStateException::class.java) { StudyPages.quizzes(Jsoup.parse("<main class=dash><div class=mq-empty></div></main>")) }
    }
    @Test fun rankingAndEveryLessonMustBelongToTheSameCourse() {
        val doc=QuizFixture.doc()
        doc.selectFirst(".mq-item")!!.attr("href",QuizFixture.first.replace("fixture-course","other-course"))
        assertThrows(IllegalStateException::class.java) { StudyPages.quizzes(doc) }
    }
    @Test fun nextAndEntryCannotTurnAChangedAttemptActionIntoAnInnocentLesson() {
        for(selector in listOf(".mq-next",".mq-item")) {
            val doc=QuizFixture.doc(); val link=doc.selectFirst(selector)!!
            link.attr("href",link.attr("href")+"?attempt=fixture")
            assertThrows(IllegalStateException::class.java) { StudyPages.quizzes(doc) }
        }
    }
    @Test fun completedOrUnknownRowsAreNotAvailableQuizActions() {
        val doc=QuizFixture.doc()
        doc.selectFirst(".mq-item__start")!!.attr("class","mq-item__result").text("Fixture result")
        assertThrows(IllegalStateException::class.java) { StudyPages.quizzes(doc) }
    }
    private fun library(slug:String=QuizFixture.slug)=Library(LibraryState.Ready,
        listOf(Enrollment("Fixture",Site.ROOT+QuizFixture.first.replace(QuizFixture.slug,slug),"",0,0)))
    @Test fun summaryProgressAndNextAreReadVerbatimWithoutLoadingOtherLinks() {
        val calls=mutableListOf<String>()
        val result=EnrolledQuizzes.load(library(),{true}) { url->calls+=url;QuizFixture.doc() } as QuizOverview
        assertEquals(listOf(StudyRoutes.QUIZZES),calls)
        assertEquals(QuizFixture.summary,result.summary)
        val group=result.groups.single()
        assertEquals(QuizFixture.progress+" ০%",group.progress)
        assertEquals(QuizNext("পরবর্তী কুইজ · ২.২","Fixture next"),group.next)
        assertEquals(listOf("০","—","—","—"),group.stats.map { it.second })
        assertEquals(listOf(Site.ROOT+QuizFixture.first,Site.ROOT+QuizFixture.second),group.entries.map { it.url })
    }
    @Test fun incompleteHiddenDuplicateAndContradictoryPagesFailClosed() {
        val changes:List<(Document)->Unit> = listOf(
            { it.select(".mq-next").remove() },
            { it.selectFirst(".mq-progress")!!.attr("hidden","") },
            { it.selectFirst(".mq-item")!!.attr("href",QuizFixture.second) },
            { it.selectFirst(".mq-item__body")!!.append("<span class='mq-item__result'>Fixture grade</span>") },
            { it.selectFirst(".mq-next")!!.attr("href",QuizFixture.second.replace("000000000002","000000000009")) },
            { it.selectFirst(".mq-stats dt")!!.text("Unexpected label") },
            { it.selectFirst(".mq")!!.append("<form><button>Fixture action</button></form>") }
        )
        for(change in changes) {
            val doc=QuizFixture.doc(); change(doc)
            assertSame(UnknownQuizPage,EnrolledQuizzes.load(library(),{true}) { doc })
        }
    }
    @Test fun sessionOrCourseChangeDoesNotDiscloseAnyQuizOrNavigation() {
        var calls=0;var current=true
        assertThrows(SignInNeeded::class.java) { EnrolledQuizzes.load(library(),{false}) { calls++;QuizFixture.doc() } }
        assertSame(UnknownQuizPage,EnrolledQuizzes.load(Library(LibraryState.Ready),{true}) { calls++;QuizFixture.doc() })
        assertEquals(0,calls)
        assertThrows(SignInNeeded::class.java) { EnrolledQuizzes.load(library(),{current}) { calls++;current=false;QuizFixture.doc() } }
        assertEquals(1,calls)
        assertSame(UnknownQuizPage,EnrolledQuizzes.load(library("other-fixture"),{true}) { QuizFixture.doc() })
    }
    @Test fun multipleCourseSectionsDoNotAssumeOnlyOneEnrollment() {
        val doc=QuizFixture.doc()
        val second=doc.selectFirst("section")!!.outerHtml().replace("fixture-course","other-fixture").replace("Fixture course","Fixture B")
        doc.selectFirst("main")!!.append(second)
        val state=Library(LibraryState.Ready,library().courses+library("other-fixture").courses)
        val result=EnrolledQuizzes.load(state,{true}) { doc } as QuizOverview
        assertEquals(listOf("Fixture course","Fixture B"),result.groups.map { it.course })
        assertSame(UnknownQuizPage,EnrolledQuizzes.load(library(),{true}) { doc })
    }
}
