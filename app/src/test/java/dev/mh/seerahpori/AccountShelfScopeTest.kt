package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class AccountShelfScopeTest {
    // Entirely invented test routes and titles, never observed learner data.
    private fun row(id:String,title:String) = """<li class="shelf__item"><div class="shelf__body">
        <h3 class="shelf__title">$title</h3><p class="shelf__course">Fixture author</p>
        <p class="shelf__via">Fixture course</p><div class="shelf__links">
        <a class="shelf__read" href="/dashboard/books/$id">Read</a></div></div></li>"""
    private val head="<header class='my-courses__head'><h1>আমার বই</h1></header>"
    private val ownedHeading="<h2 class='my-books__heading'>ই-বুক</h2>"

    @Test fun ownedMembershipComesOnlyFromEbookSectionNotALookalikeOutsideIt() {
        val doc=Jsoup.parse("<main class='dash'>"+head+ownedHeading+"<ul class='shelf'>"+row("fixture-a","Owned title")+
            "</ul><aside><ul>"+row("fixture-b","Outside owned shelf")+"</ul></aside></main>")
        assertEquals(listOf("Owned title"),StudyPages.books(doc).map { it.title })
    }
    @Test fun unrelatedEmptyMarkerCannotImpersonateAuthenticatedEmptyShelf() {
        assertThrows(IllegalStateException::class.java) {
            StudyPages.books(Jsoup.parse("<main><p class='my-books__none'>Unknown page</p></main>"))
        }
    }
    @Test fun privateReaderActionRejectsQueryAndFragmentRatherThanGuessingRoute() {
        assertNull(StudyRoutes.book("/dashboard/books/fixture-a?next=wrong"))
        assertNull(StudyRoutes.book("/dashboard/books/fixture-a#extra"))
    }
    @Test fun readerDoesNotInferDocumentAccessFromAnUnlabelledIframe() {
        val doc=Jsoup.parse("""<main><h1 class="reader__title">Synthetic</h1>
            <iframe src="https://drive.google.com/file/d/fixture-id/view"></iframe></main>""")
        assertThrows(IllegalStateException::class.java) { StudyDocuments.reader(doc) }
    }
}
