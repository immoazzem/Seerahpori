package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicCourseReadingTest {
    private val url=Site.CATALOG+"/ordinary"
    private fun parse(body:String,target:String=url)=PublicCourseDetails.parse(target,Jsoup.parse(
        "<main><div class='course-main'><h1 class='course-head__title'>Published title</h1>"+body+"</div></main>"))

    @Test fun overviewKeepsPublishedOrderAndLongParagraphsWithoutPickingUnrelatedOrHiddenText() {
        val end="long ".repeat(180)+"final word"
        val data=parse("""<aside><p class='course-head__desc'>Not the course overview</p></aside>
            <header class='course-head'><p class='course-head__desc'> First <strong>paragraph</strong><span hidden>private decoy</span> </p>
            <p class='course-head__desc'>   </p><p class='course-head__desc' aria-hidden='true'>No</p>
            <p class='course-head__desc'>$end</p></header>
            <section class='curriculum'><p class='course-head__desc'>Lesson copy</p></section>""")
        assertEquals(listOf("First paragraph",end),data.overview)
        assertTrue(data.instructors.isEmpty())
    }

    @Test fun biographiesStayWithTheirNamedCardMissingRolesStayEmptyAndLinksAreOnlyText() {
        val data=parse("""<section class='course-block'><ul class='instructors'>
            <li class='instructor'><div class='instructor__body'>
              <h3 class='instructor__name'>One</h3><p class='instructor__designation'>Role one</p>
              <p class='instructor__bio'>First bio.</p><p class='instructor__bio'>Second paragraph.</p></div></li>
            <li class='instructor'><div class='instructor__body'><h3 class='instructor__name'>Two</h3>
              <p class='instructor__bio'>Their <a href='/checkout'>published phrase</a>.</p></div></li>
            <li class='instructor'><div class='instructor__body'><p class='instructor__bio'>Unattributed.</p></div></li>
            <li hidden class='instructor'><div class='instructor__body'><h3 class='instructor__name'>Hidden</h3></div></li>
            <li class='instructor'><div class='instructor__body'><h3 class='instructor__name'>Three</h3></div></li>
            </ul></section><p class='instructor__bio'>Not an instructor card</p>""")
        assertEquals(listOf(PublicInstructor("One","Role one",listOf("First bio.","Second paragraph.")),
            PublicInstructor("Two","",listOf("Their published phrase.")),PublicInstructor("Three")),data.instructors)
    }

    @Test fun bundlesAndUnscopedLookalikesDoNotInheritCourseFields() {
        val body="""<header class='course-head'><p class='course-head__desc'>About a course</p></header>
            <section class='course-block'><ul class='instructors'><li class='instructor'><div class='instructor__body'>
            <h3 class='instructor__name'>Teacher</h3></div></li></ul></section>"""
        val bundle=parse(body,Site.ROOT+"/bundles/example")
        assertTrue(bundle.overview.isEmpty());assertTrue(bundle.instructors.isEmpty())
        val ordinary=parse("<aside>"+body+"</aside>")
        assertTrue(ordinary.overview.isEmpty());assertTrue(ordinary.instructors.isEmpty())
    }
}
