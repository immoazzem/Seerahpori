package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

internal enum class CampaignState { LISTED, EXPIRED, UNVERIFIED }
internal data class CampaignPrice(val current: String, val previous: String, val savings: String)
internal data class CampaignInfo(
    val title: String,
    val introduction: String,
    val features: List<String>,
    val books: List<String>,
    val preview: String?,
    val couponControl: Boolean,
    val deadline: Instant?,
    private val price: CampaignPrice?,
    private val observedAt: Instant,
    private val observedTick: Long = System.nanoTime(),
    val curriculum: List<PublicModule> = emptyList(),
    val bookDetails: Map<String,CampaignBook> = emptyMap(),
    val guide: CampaignGuide = CampaignGuide(),
    val heroClip: LessonVideo? = null,
) {
    fun state(now: Instant): CampaignState = when {
        deadline == null || price == null -> CampaignState.UNVERIFIED
        !now.isBefore(deadline) -> CampaignState.EXPIRED
        else -> CampaignState.LISTED
    }
    fun priceAt(now: Instant): CampaignPrice? = price.takeIf { state(now) == CampaignState.LISTED }

    // Do not extend an offer because the wall clock moves backwards while it is on screen.
    fun currentTime(wall: Instant = Instant.now(), tick: Long = System.nanoTime()): Instant =
        maxOf(wall, observedAt.plusNanos((tick - observedTick).coerceAtLeast(0L)))
}

internal object PublicCampaign {
    const val PATH = "/lp/quran-shikhi"
    const val URL = Site.ROOT + PATH
    const val BUNDLE = Site.ROOT + "/bundles/quran-shikhi-bundle"

    fun fromBundle(parent: String, raw: String?): String? =
        URL.takeIf { parent == BUNDLE && (raw == PATH || raw == URL) }

    /** One exact anonymous first-party GET. No response text, form fields, tokens, accounts or cookies are logged. */
    private fun source(): Pair<Document,Instant> {
        val reply = Jsoup.connect(URL).userAgent("Seerahpori Study Android (public reader)")
            .header("Accept", "text/html").header("Cache-Control", "no-cache")
            .followRedirects(false).timeout(18000).maxBodySize(2 * 1024 * 1024).execute()
        require(reply.statusCode() == 200 && reply.url().toExternalForm() == URL)
        require(reply.contentType()?.startsWith("text/html", ignoreCase = true) == true)
        val server = reply.header("Date")?.let { runCatching { ZonedDateTime.parse(it, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant() }.getOrNull() }
        val age = reply.header("Age")?.toLongOrNull()?.coerceIn(0L, 366L * 86400L) ?: 0L
        return reply.parse() to maxOf(Instant.now(), server?.plusSeconds(age) ?: Instant.MIN)
    }

    fun fetch():CampaignInfo = source().let { (doc,observed)->parse(doc,observed) }

    // Opening the guide never reads an expanded biography. A tap checks a fresh anonymous
    // copy of the same canonical campaign, using visible teacher identity, not an old DOM ID.
    fun fetchInstructor(key:CampaignInstructorKey):List<String>? = readInstructor(source().first,key)

    fun readInstructor(doc:Document,key:CampaignInstructorKey):List<String>? {
        val main=campaignMain(doc) ?: return null
        return CampaignLearningGuide.instructor(main,key)
    }

    private fun campaignMain(doc:Document):Element? {
        val canonical=doc.select("head link[rel=canonical][href]").singleOrNull()?.attr("href")
        if(canonical!=PATH && canonical!=URL) return null
        return doc.select("main").singleOrNull()
    }

    private fun Element.one(selector: String): Element =
        requireNotNull(select(selector).singleOrNull()) { "Campaign layout changed" }

    private fun Element.copyText(): String {
        val clean = clone()
        clean.select("script, style, iframe, form, input, svg, template, [hidden]").remove()
        return clean.text().trim().also { require(it.isNotBlank() && it.length <= 3000) }
    }
    private fun Element.optional(selector: String) = select(selector).singleOrNull()?.copyText().orEmpty()

    internal fun heroClip(doc:Document):LessonVideo? {
        if(doc.location()!=URL) return null
        val hero=campaignMain(doc)?.select("section.lp-hero")?.singleOrNull() ?: return null
        val frame=hero.select("iframe,video,source,embed,object").singleOrNull() ?: return null
        if(frame.tagName()!="iframe" || !PublicCourseDetails.activeControl(frame) ||
            listOf("srcdoc","sandbox","data-src").any(frame::hasAttr)) return null
        val src=frame.attr("src")
        val uri=runCatching { java.net.URI(src) }.getOrNull() ?: return null
        if(uri.scheme!="https" || uri.rawAuthority!="iframe.mediadelivery.net" || uri.rawFragment!=null) return null
        val flags=uri.rawQuery?.split("&").orEmpty()
        if(flags.any { !it.matches(Regex("(autoplay|preload|responsive|loop|muted)=(true|false|0|1)")) } ||
            flags.distinctBy { it.substringBefore('=') }.size!=flags.size) return null
        return LessonVideo.parse(src)?.takeIf { it.token==null && it.expires==null }
    }

    fun parse(doc: Document, observedAt: Instant): CampaignInfo {
        val main = requireNotNull(campaignMain(doc)) { "Campaign layout changed" }
        val hero = main.one("section.lp-hero")
        val card = main.select("section#price.lp-price .lp-price__card").singleOrNull()
        val timers = main.select(".offer-timer time")
        val dates = timers.map { runCatching { Instant.parse(it.attr("datetime")) }.getOrNull() }
        // Never infer a deadline from a rendered countdown, cookie-specific code, or another offer.
        val deadline = if (card?.select(".offer-timer time")?.size == 1 && dates.size in 1..8 && dates.none { it == null })
            dates.distinct().singleOrNull() else null
        val current = card?.optional(".price-card__price .price-card__final").orEmpty()
        val price = if (card != null && current.isNotEmpty()) CampaignPrice(current,
            card.optional(".price-card__price .price-card__original"), card.optional(".price-card__save")) else null
        val ebookRows = main.select(".lp-ebooks .lp-ebooks__grid > li.lp-ebook:not(.lp-ebook--more)")
        require(ebookRows.size <= 180)
        val previews = hero.select(".lp-hero__actions > a.lp-hero__free[href]")
        val link = previews.singleOrNull()?.takeIf { PublicCourseDetails.activeControl(it) && !it.hasAttr("download") && !it.hasAttr("onclick") }?.attr("href").orEmpty()
        val normalized = if (link.startsWith("/") && !link.startsWith("//")) Site.ROOT + link else link
        val course = courses.single { it.slug == "quran-shikhi" }
        val knownPreview = course.samples.singleOrNull { course.preview(it) == normalized }?.let(course::preview)
        val features = hero.select(".lp-hero__badges > li").also { require(it.size <= 24) }
        val titles=ebookRows.mapNotNull { row ->
            row.select(".lp-ebook__title").singleOrNull()?.let { title ->
                try { title.copyText() } catch(_:IllegalArgumentException) { null }
            }
        }
        val uses=titles.groupingBy { it }.eachCount()
        val details=CampaignBooks.read(doc).filterKeys { uses[it]==1 }
        return CampaignInfo(hero.one("h1.lp-hero__title").copyText(), hero.one("p.lp-hero__highlight").copyText(),
            features.map { it.copyText() }, titles,
            knownPreview, card?.select(".enroll__coupon > .coupon__toggle")?.isNotEmpty() == true,
            deadline, price, observedAt, curriculum = CampaignCurriculum.read(main), bookDetails = details, guide = CampaignLearningGuide.read(main), heroClip=heroClip(doc))
    }
}

