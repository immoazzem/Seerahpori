package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** One receipt, never a cookie or a persisted deadline. Production supplies elapsedRealtimeNanos so
 * suspend counts, subsequent wall-clock edits cannot extend the offer, and new reads get a new clock. */
internal class CourseFeeClock private constructor(private val observed:Instant, private val tickAtReceipt:Long,
    private val ticks:()->Long) {
    fun now():Instant=observed.plusNanos((ticks()-tickAtReceipt).coerceAtLeast(0L))
    companion object {
        fun capture(wall:Instant,date:String?,age:String?,ticks:()->Long):CourseFeeClock {
            val tick=ticks()
            val seconds=age?.toLongOrNull()?.takeIf { it>=0 } ?: 0L
            val server=date?.let { runCatching {
                ZonedDateTime.parse(it,DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().plusSeconds(seconds)
            }.getOrNull() }
            return CourseFeeClock(if(server!=null && server>wall) server else wall,tick,ticks)
        }
    }
}

internal enum class CourseOfferState { LISTED, EXPIRED, UNVERIFIED }

/** No window on an ordinary untimed course. A present window with no verified end is different:
 * the page advertises timing, but the reader must not present the promotional price as current. */
class PublicCourseOfferWindow internal constructor(val end:Instant?,private val clock:CourseFeeClock) {
    internal fun now():Instant=clock.now()
    internal fun state(now:Instant)=when {
        end==null -> CourseOfferState.UNVERIFIED
        now>=end -> CourseOfferState.EXPIRED
        else -> CourseOfferState.LISTED
    }
}

internal object OrdinaryCourseOffers {
    private const val endsLabel="অফার শেষ হতে বাকি"
    private val hiddenClasses=setOf("hidden","is-hidden","d-none","invisible","visually-hidden","sr-only")
    private val zeroOpacity=Regex("""(?:^|;)opacity:(?:0(?:\.0+)?|\.0+)%?(?:!important)?(?:;|$)""")
    private fun visible(node:Element):Boolean=PublicCourseDetails.activeControl(node) &&
        (sequenceOf(node)+node.parents().asSequence()).none { el ->
            val style=el.attr("style").lowercase().replace(Regex("\\s+"),"")
            el.classNames().any { it.lowercase() in hiddenClasses } || "content-visibility:hidden" in style ||
                "visibility:collapse" in style || zeroOpacity.containsMatchIn(style) ||
                el.normalName() in setOf("a","button","dialog","details") || el.attr("role").lowercase() in setOf("link","button")
        }

    private fun label(node:Element,css:String,expected:String):Boolean {
        val field=node.children().singleOrNull { it.normalName()=="span" && it.hasClass(css) } ?: return false
        return visible(field) && field.children().isEmpty() && field.ownText()==expected
    }
    /** Read only the visible public control's absolute datetime. Its digit cells are decorative;
     * their text/ARIA labels are not a clock, and no scripts, forms or stored state are read. */
    private fun instant(timer:Element,cls:String):Instant? {
        if(!visible(timer)) return null
        val node=timer.select("time").singleOrNull() ?: return null
        if(node.parent()!==timer || !node.hasClass(cls) || !visible(node) || !node.hasAttr("datetime")) return null
        val iso=node.attr("datetime")
        if(iso.length !in 20..40 || !iso.take(4).all(Char::isDigit) || iso[4]!='-') return null
        return runCatching { Instant.parse(iso) }.getOrNull()
    }

    fun read(url:String,doc:Document,selectedCard:Element?,clock:CourseFeeClock):PublicCourseOfferWindow? {
        if(PublicCourseRoutes.detail(url)!=url || !url.startsWith(Site.CATALOG+"/")) return null
        val main=doc.select("main").singleOrNull()
        val owner=main?.closest(".page")
        val scope=owner ?: doc.body()
        fun relevantBar(el:Element):Boolean=el.closest("footer,header,nav")==null &&
            (owner==null || el.closest(".page")===owner)
        // Discover evidence more broadly than the accepted layout. If a publisher nests the selected
        // card or sticky strip differently, keep its marker as a warning, never verify it by guessing.
        val markers=".offer-timer, .offer-timer--card, .offer-timer--inline, .offer-timer__units, .offer-timer__inline-time"
        val cardHints=doc.select("main .price-card").flatMap { it.select(markers) }
        val barHints=scope.select(".enroll-bar").filter(::relevantBar).flatMap { it.select(markers) }
        val hints=cardHints+barHints
        if(hints.isEmpty()) return null
        val unknown=PublicCourseOfferWindow(null,clock)
        if(main==null) return unknown
        val primary=main.select("aside.course-aside > .price-card > .offer-timer").filter {
            it.parent()?.parent()?.parent()?.let { l -> l.hasClass("course-layout") && l.parent()===main }==true
        }
        val copies=scope.select(".page > .enroll-bar > .enroll-bar__inner > .enroll-bar__info > .enroll-bar__pricing > .offer-timer").filter(::relevantBar)
        val containers=(primary.toList()+copies.toList()).toSet()
        if(hints.any { it.closest(".offer-timer") !in containers }) return unknown
        val page=main.parent()?.takeIf { it.hasClass("page") } ?: return unknown
        val canonical=doc.select("head link[rel]").filter { node ->
            node.attr("rel").split(Regex("\\s+")).any { it.equals("canonical",true) }
        }.singleOrNull() ?: return unknown
        if(PublicCourseRoutes.detail(canonical.attr("href"))!=url || doc.location().let {it.isNotBlank() && it!=url}) return unknown
        val layout=main.children().singleOrNull { it.hasClass("course-layout") } ?: return unknown
        val aside=layout.children().singleOrNull { it.normalName()=="aside" && it.hasClass("course-aside") } ?: return unknown
        val card=aside.children().singleOrNull { it.hasClass("price-card") }
        if(card==null || card!==selectedCard || !visible(card)) return unknown
        val row=card.children().singleOrNull { it.hasClass("price-card__price") } ?: return unknown
        val price=card.select(".price-card__final").singleOrNull() ?: return unknown
        if(price.parent()!==row || !visible(price) || price.children().isNotEmpty() || price.ownText().isBlank()) return unknown
        val timer=primary.singleOrNull() ?: return unknown
        if(timer.parent()!==card || timer.normalName()!="div" || !timer.hasClass("offer-timer--card")) return unknown
        val head=timer.children().singleOrNull { it.normalName()=="p" && it.hasClass("offer-timer__head") } ?: return unknown
        if(!label(head,"offer-timer__label","স্পেশাল অফার") || !label(head,"offer-timer__ends",endsLabel)) return unknown
        val end=instant(timer,"offer-timer__units") ?: return unknown
        if(copies.size>1) return unknown
        copies.singleOrNull()?.let { copy ->
            if(copy.closest(".page")!==page || copy.normalName()!="p" || !copy.hasClass("offer-timer--inline") ||
                !label(copy,"offer-timer__inline-label",endsLabel) || instant(copy,"offer-timer__inline-time")!=end) return unknown
        }
        return PublicCourseOfferWindow(end,clock)
    }
}
