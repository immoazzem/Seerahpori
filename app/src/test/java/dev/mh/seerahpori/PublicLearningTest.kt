package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicLearningTest {
    // Invented fixture text. No website content, names, tracking, video identifiers or private data.
    private val html="""
        <main><section class="hero"><h1 class="hero__title">Learn<br>together</h1>
          <p class="hero__lead">A guide</p><ul class="hero__tags"><li class="hero__tag">Stories</li></ul>
          <div class="hero__actions"><a href="/courses">Explore courses</a><a href="/quiz">Practice</a></div>
          <ul class="hero__stats"><li class="hero__stat"><strong><span>100</span>+</strong> students</li>
          <li class="hero__stat"><span class="hero__stars" role="img" aria-label="4 out of 5 stars"></span><span aria-hidden="true">4/5</span></li></ul></section>
        <section class="problems"><h2 class="problems__title">Challenges</h2><p class="problems__lead">Where to start?</p>
          <div class="problems__grid"><article class="problem-card"><h3 class="problem-card__title">Recall</h3>
            <ul class="problem-card__points"><li>Step one</li><li>Step two</li></ul></article></div></section>
        <section class="intro"><h2 class="intro__title">Method</h2><p class="intro__lead">Practice daily</p>
          <ul class="intro__points"><li>Review</li><li>Revisit</li></ul><iframe src="https://example.invalid/private"></iframe></section>
        <section class="vision"><h2 class="vision__title">Vision</h2><p class="vision__lead">Together</p></section>
        <section class="voices"><h2 class="voices__title">Learner voices</h2>
          <div class="marquee__group"><figure class="voice"><blockquote class="voice__quote">First experience</blockquote>
            <figcaption>Test Name</figcaption></figure>
            <figure class="voice"><blockquote class="voice__quote">Second experience</blockquote></figure>
            <figure class="voice"><blockquote class="voice__quote">First experience</blockquote></figure></div>
          <div class="marquee__group" aria-hidden="true"><blockquote class="voice__quote">Duplicate presentation</blockquote></div></section>
        <section><input value="do not show"><p>Private unrelated block</p></section></main>
    """.trimIndent()
    private fun read(body:String=html)=PublicLearning.parse(Jsoup.parse(body,PublicHelp.ROOT))
    @Test fun parsesDistinctScopedPublicSectionsFromCurrentDocument() {
        val p=read()
        assertEquals("Learn together",p.title)
        assertEquals("A guide",p.lead)
        assertEquals(listOf("Stories"),p.topics)
        assertEquals(listOf("100+ students","4 out of 5 stars"),p.stats)
        assertEquals("Challenges",p.challengeTitle)
        assertEquals("Where to start?",p.challengeLead)
        assertEquals("Recall",p.challenges.single().title)
        assertEquals(listOf("Step one","Step two"),p.challenges.single().points)
        assertEquals("Method",p.method.title); assertEquals(listOf("Review","Revisit"),p.method.points)
        assertEquals("Practice daily",p.method.body); assertEquals("Together",p.vision.body)
        assertEquals(listOf("First experience","Second experience"),p.voices)
        assertEquals(listOf(Site.CATALOG,Site.QUIZ),p.actions.map { it.second })
        assertEquals("Explore courses",p.actions.first().first)
        for (excluded in listOf("Test Name","example.invalid","Duplicate presentation","Private unrelated block","do not show")) {
            assertFalse(p.toString().contains(excluded))
        }
    }
    @Test fun linksNeverRunArbitraryOrGatedActionsAndAbsentLinksStayAbsent() {
        val p=read(html.replace("href=\"/courses\"","href=\"https://example.invalid/courses\"")
            .replace("href=\"/quiz\"","href=\"/quiz/start?claim=1\""))
        assertTrue(p.actions.isEmpty())
        assertTrue(read(html.replace("<a href=\"/courses\">Explore courses</a>","")).actions.none { it.second==Site.CATALOG })
    }
    @Test fun ratingWithoutAccessibleLabelUsesPublishedVisibleValue() {
        assertEquals("4/5",read(html.replace("aria-label=\"4 out of 5 stars\"","")).stats[1])
    }
    @Test fun noReviewsAndNoStatsAreNotMistakenForAPublishedZeroOrScore() {
        val missing=html.replace("hero__stats","retired-stats").replace("class=\"voices\"","class=\"removed\"")
        assertTrue(read(missing).stats.isEmpty()); assertTrue(read(missing).voices.isEmpty())
    }
    @Test fun changedRequiredSectionsAndDuplicateTitlesFailClosed() {
        for(bad in listOf(html.replace("problems__title","other"),html.replace("intro__points","other"),
            html.replace("class=\"vision\"","class=\"other\""),html.replace("Learn<br>together</h1>","One</h1><h1 class='hero__title'>Two</h1>"),
            "<main><form>sign in</form></main>")) assertThrows(IllegalArgumentException::class.java) { read(bad) }
    }
    @Test fun refreshedStatsComeFromTheNewPageAndNeverCachedAsConstants() {
        assertEquals("123+ students",read(html.replace("100","123")).stats.first())
    }
}
