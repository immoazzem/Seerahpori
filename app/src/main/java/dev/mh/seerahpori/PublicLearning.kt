package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

internal data class LearningSection(val title: String, val body: String, val points: List<String> = emptyList())
internal data class LearningGuide(
    val title: String,
    val lead: String,
    val topics: List<String>,
    val stats: List<String>,
    val challengeTitle: String,
    val challengeLead: String,
    val challenges: List<LearningSection>,
    val method: LearningSection,
    val vision: LearningSection,
    val voicesTitle: String,
    val voices: List<String>,
    val actions: List<Pair<String, String>>,
)

/** Anonymous, first-party page only. Server copy is transient; no scripts, embeds or author identities are loaded. */
internal object PublicLearning {
    const val SECTION = PublicHelp.ROOT + "#intro"

    fun fetch(): LearningGuide = parse(PublicHelp.fetch())

    private fun Element.one(selector: String): Element =
        requireNotNull(select(selector).singleOrNull()) { "Learning guide layout changed" }

    // Extract the allowlisted visible text only. Never expose form values, scripts, or embed URLs.
    private fun Element.copyText(): String {
        val clean = clone()
        clean.select("script, style, iframe, svg, form, input, button, textarea, template, [hidden]").remove()
        return clean.text().trim().also { require(it.isNotEmpty() && it.length <= 3000) }
    }

    private fun Element.words(selector: String, required: Boolean = true): List<String> =
        select(selector).also { require(it.size <= 36 && (!required || it.isNotEmpty())) }.map { it.copyText() }

    fun parse(doc: Document): LearningGuide {
        val main = doc.one("main")
        val hero = main.one("section.hero")
        val problems = main.one("section.problems")
        val intro = main.one("section.intro")
        val vision = main.one("section.vision")
        val voices = main.select("section.voices").also { require(it.size <= 1) }.singleOrNull()
        val statRows = hero.select("ul.hero__stats > li.hero__stat").also { require(it.size <= 12) }
        val stats = statRows.map { row ->
            val label = row.selectFirst(".hero__stars[role=img][aria-label]")?.attr("aria-label")?.trim().orEmpty()
            if (label.isEmpty()) row.copyText() else label.also { require(it.length <= 150) }
        }
        val cards = problems.select(".problems__grid > article.problem-card").also { require(it.size in 1..24) }
        // Site repeats the same quotes to animate its carousel. Neither clones nor names are needed.
        val quotes = voices?.select(".marquee__group:not([aria-hidden=true]) figure.voice > blockquote.voice__quote")
            ?.also { require(it.size <= 160) }?.map { it.copyText() }?.distinct().orEmpty()
        val routes = hero.select(".hero__actions > a[href]").mapNotNull { a ->
            val destination = when (a.attr("href")) {
                "/courses", Site.CATALOG -> Site.CATALOG
                "/quiz", Site.QUIZ -> Site.QUIZ
                else -> return@mapNotNull null
            }
            a.copyText() to destination
        }.distinctBy { it.second }
        return LearningGuide(
            hero.one("h1.hero__title").copyText(), hero.one("p.hero__lead").copyText(),
            hero.words(".hero__tags > li.hero__tag", required = false), stats,
            problems.one("h2.problems__title").copyText(), problems.one("p.problems__lead").copyText(),
            cards.map { LearningSection(it.one("h3.problem-card__title").copyText(), "", it.words(".problem-card__points > li")) },
            LearningSection(intro.one("h2.intro__title").copyText(), intro.one("p.intro__lead").copyText(), intro.words(".intro__points > li")),
            LearningSection(vision.one("h2.vision__title").copyText(), vision.one("p.vision__lead").copyText()),
            voices?.one("h2.voices__title")?.copyText().orEmpty(), quotes, routes,
        )
    }
}

