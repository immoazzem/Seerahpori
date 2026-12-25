package dev.mh.seerahpori
import org.jsoup.Jsoup
import org.junit.Test
import org.junit.Assert.*

class PublicServicesTest {
    private val legal = """
        <article class="legal__doc">
        <h1 class="legal__title">Sample policy</h1><p class="legal__lead">Introduction</p>
        <p class="legal__updated">Example revision</p>
        <section class="legal__section"><h2>First</h2><p>Paragraph A</p><ul><li>Item B</li><li>Item C</li></ul></section>
        <section class="legal__contact"><h2>Contact</h2><p>Contact guidance</p><a href="https://example.invalid">External</a></section>
        </article>"""
    private val quiz = PublicPracticeFixture.html()
    @Test fun policyPreservesOrderedParagraphsAndListItems() {
        val policy = PublicServices.policy(Site.POLICY,Jsoup.parse(legal))
        assertEquals("Sample policy",policy.title)
        assertEquals("Example revision",policy.updated)
        assertEquals(listOf("Paragraph A","• Item B","• Item C"),policy.sections.first().lines)
        assertEquals(listOf("Contact guidance"),policy.sections.last().lines)
    }
    @Test fun rejectsUnknownServiceAndMalformedPolicy() {
        assertTrue(runCatching { PublicServices.policy(Site.QUIZ,Jsoup.parse(legal)) }.isFailure)
        assertTrue(runCatching { PublicServices.policy(Site.POLICY,Jsoup.parse(legal.replace("legal__contact","other"))) }.isFailure)
        assertFalse(PublicServices.allowed(Site.POLICY+"?redirect=bad"))
    }
    @Test fun practiceReadsOptionsAndAccountWarningWithoutHiddenInputs() {
        val result=PublicServices.practice(Jsoup.parse(quiz))
        assertEquals(listOf("Mixed","Easy","Medium","Advanced"),result.difficulties.map { it.title })
        assertEquals(listOf("10","20","50"),result.lengths.map { it.title })
        assertEquals("An account may be created or linked.",result.warning)
        assertFalse(result.toString().contains("ignored-private"))
    }
    @Test fun malformedQuizFailsClosed() {
        assertTrue(runCatching { PublicServices.practice(Jsoup.parse(quiz.replace("cq-note","missing"))) }.isFailure)
        assertTrue(runCatching { PublicServices.practice(Jsoup.parse(quiz.replace("cq-tiles--4","missing"))) }.isFailure)
    }
}
