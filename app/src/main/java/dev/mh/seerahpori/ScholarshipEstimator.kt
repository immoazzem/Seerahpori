package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** Public descriptive data only. The account/contact form and its payment action are never read. */
data class ScholarshipOffer(val url:String, val title:String, val unit:Long)
internal data class ScholarshipPlan(val offer:ScholarshipOffer, val presets:List<Int>, val initial:Int)
internal data class ScholarshipQuote(val learners:Int, val total:Long, val unused:Long)

internal object ScholarshipEstimator {
    private val path=Regex("/scholarship/give/course/[a-z0-9]+(?:-[a-z0-9]+)*")
    private const val MAX_LEARNERS=500
    private val digits=Regex("[0-9০-৯]+")
    private val grouped=Regex("(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,2}(?:,[0-9]{2})*,[0-9]{3})")
    private val hiddenStyle=Regex("""(?:^|;)\s*(?:display\s*:\s*none|visibility\s*:\s*(?:hidden|collapse)|content-visibility\s*:\s*hidden)\s*(?:!\s*important\s*)?(?:;|$)""",RegexOption.IGNORE_CASE)
    private fun Element.shown():Boolean = (sequenceOf(this)+parents().asSequence()).none {
        it.hasAttr("hidden") || it.attr("aria-hidden").trim().equals("true",true) ||
            it.hasAttr("inert") || hiddenStyle.containsMatchIn(it.attr("style"))
    }
    private fun Element.one(css:String):Element=select(css).singleOrNull()?.takeIf { it.shown() } ?: error("Public estimate changed")
    internal fun url(raw:String):String? {
        val relative=raw.removePrefix(Site.ROOT)
        return if(relative.length<=120 && path.matches(relative)) Site.ROOT+relative else null
    }
    private fun latin(raw:String)=raw.map { if(it in '০'..'৯') '0'+(it-'০') else it }.joinToString("")
    private fun whole(raw:String):Long?=raw.takeIf { it.length in 1..18 && digits.matches(it) }?.let { latin(it).toLongOrNull() }
    private fun money(raw:String):Long? {
        if(!raw.startsWith("৳")) return null
        val n=latin(raw.drop(1).trim())
        if(!digits.matches(n) && !grouped.matches(n)) return null
        return whole(n.replace(",",""))?.takeIf { it>0 }
    }
    fun offer(card:Element,title:String):ScholarshipOffer?=runCatching {
        val link=card.one("a.sch-card__cta[href]")
        require(link.text()=="স্কলারশিপ দিন" && card.one(".gift-card__title").text()==title)
        val dest=checkNotNull(url(link.attr("href")))
        val price=card.one(".sch-card__price")
        val parts=price.children()
        require(parts.size==2 && parts.all { it.normalName()=="span" && it.shown() && it.children().isEmpty() })
        require(parts[0].hasClass("sch-price-label") && parts[0].text()=="একজনের স্কলারশিপ")
        val unit=checkNotNull(money(parts[1].text()))
        ScholarshipOffer(dest,title,unit)
    }.getOrNull()

    fun load(offer:ScholarshipOffer,catalog:()->DiscoveryInfo={PublicDiscovery.load(Site.SCHOLARSHIP)},
             read:(String)->Document=::fetch):ScholarshipPlan {
        require(url(offer.url)==offer.url && offer.unit>0)
        val list=catalog()
        require(list.route==Site.SCHOLARSHIP)
        val fresh=list.cards.mapNotNull { it.planner }.singleOrNull { it.url==offer.url }
        require(fresh==offer) { "The published offer has changed" }
        return parse(offer,read(offer.url))
    }
    private fun fetch(url:String):Document {
        require(ScholarshipEstimator.url(url)==url)
        val response=Jsoup.connect(url).userAgent("Seerahpori Study Android (public reader)")
            .followRedirects(false).timeout(15000).maxBodySize(2_000_000).execute()
        require(response.statusCode()==200 && response.url().toString()==url && response.contentType()?.startsWith("text/html",true)==true)
        return response.parse()
    }
    fun parse(offer:ScholarshipOffer,doc:Document):ScholarshipPlan {
        require(url(offer.url)==offer.url && offer.unit>0 && doc.location()==offer.url)
        val main=doc.one("main")
        require(main.one("a.checkout__back[href]").attr("href")=="/scholarship")
        val panel=main.one("section[aria-labelledby=sch-give-form]")
        val modes=panel.one(".sch-mode").children()
        require(modes.size==2 && modes.all { it.normalName()=="button" && it.hasClass("sch-mode__tab") &&
            it.attr("type")=="button" && it.attr("role")=="tab" && it.shown() && !it.hasAttr("disabled") })
        require(modes.map { it.text() }==listOf("জন হিসেবে","টাকা হিসেবে") && modes.map { it.attr("aria-selected") }==listOf("true","false"))
        val choices=panel.one(".sch-choices").select("button")
        require(choices.size in 2..10 && choices.all { it.shown() && !it.hasAttr("disabled") && it.hasClass("sch-choice") && it.attr("type")=="button" && it.attr("aria-pressed") in setOf("true","false") })
        val custom=choices.single { it.text()=="অন্য সংখ্যা" }
        require(custom.attr("aria-pressed")=="false")
        val published=choices.filter { it!=custom }.map { button ->
            val label=button.text()
            require(label.endsWith(" জন"))
            checkNotNull(whole(label.removeSuffix(" জন"))).also { require(it in 1L..MAX_LEARNERS.toLong()) }.toInt() to (button.attr("aria-pressed")=="true")
        }
        val presets=published.map { it.first };require(presets.distinct().size==presets.size)
        val initial=published.single { it.second }.first
        val summary=main.one("aside.checkout-summary[aria-labelledby=sch-give-summary]")
        val title=summary.one(".checkout-summary__name");require(title.ownText()==offer.title && title.one(".gift-kind").text()=="কোর্স")
        val rows=summary.one("dl.checkout-summary__rows").children()
        require(rows.size==3 && rows.all { it.normalName()=="div" && it.children().map { e->e.normalName() }==listOf("dt","dd") })
        fun term(i:Int)=rows[i].one("dt").ownText()
        fun value(i:Int)=rows[i].one("dd").also { require(it.children().isEmpty()) }.text()
        require(term(0)=="একজনের স্কলারশিপ" && money(value(0))==offer.unit)
        require(term(1)=="জন" && value(1).startsWith("×") && whole(value(1).drop(1).trim())==initial.toLong())
        require(term(2)=="মোট" && rows[2].hasClass("checkout-summary__total") &&
            money(value(2))==Math.multiplyExact(offer.unit,initial.toLong()))
        return ScholarshipPlan(offer,presets,initial)
    }

    /** Count >500 is invalid; a budget above 500 shares leaves all extra taka unused. */
    fun quote(unit:Long,byAmount:Boolean,input:String):ScholarshipQuote? {
        if(unit<=0) return null
        val n=whole(input)?.takeIf { it<=9_007_199_254_740_991L } ?: return null
        if(n<=0 || (!byAmount && n>MAX_LEARNERS)) return null
        val people=if(byAmount) (n/unit).coerceAtMost(MAX_LEARNERS.toLong()) else n
        val total=try { Math.multiplyExact(unit,people) } catch(_:ArithmeticException) { return null }
        return ScholarshipQuote(people.toInt(),total,if(byAmount) n-total else 0)
    }
}
