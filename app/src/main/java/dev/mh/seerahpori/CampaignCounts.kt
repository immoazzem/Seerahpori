package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** Holds a shelf identity, never a reservation, ordinary course fee, or payment request. */
data class CampaignChoice(val url:String,val title:String,val donor:Long,val publisher:Long)
internal data class CountPreview(val choice:CampaignChoice,val counts:List<Int>,val faq:CampaignFaq?=null) {
    fun totals(count:Int):Pair<Long,Long>? {
        if(count<=0 || count !in counts || choice.donor<=0 || choice.publisher<=0) return null
        return try { Math.multiplyExact(choice.donor,count.toLong()) to Math.multiplyExact(choice.publisher,count.toLong()) }
        catch(_:ArithmeticException) { null }
    }
}

internal object CampaignCounts {
    private val layouts=mapOf("quran-shikhi" to "#course .qsp-course__card h2.qsp-title",
        "seerah-shikkha" to "#course .ssp-course__card h3")
    private val paths=layouts.keys.map { "/scholarship/course/"+it }
    fun url(raw:String):String?=raw.removePrefix(Site.ROOT).takeIf { it in paths }?.let { Site.ROOT+it }
    private val hidden=Regex("""(?:^|;)\s*(?:display\s*:\s*none|visibility\s*:\s*(?:hidden|collapse)|content-visibility\s*:\s*hidden)\s*(?:!\s*important\s*)?(?:;|$)""",RegexOption.IGNORE_CASE)
    private fun Element.visible()=(sequenceOf(this)+parents().asSequence()).none { it.hasAttr("hidden") || it.hasAttr("inert") ||
        it.attr("aria-hidden").equals("true",true) || hidden.containsMatchIn(it.attr("style")) }
    private fun Element.one(selector:String)=select(selector).single().also { require(it.visible()) }
    private fun Element.plain()=text().also { require(children().isEmpty() && visible()) }
    private fun latin(v:String)=v.map { if(it in '০'..'৯') '0'+(it-'০') else it }.joinToString("")
    private fun money(raw:String):Long {
        require(raw.startsWith("৳"))
        val s=latin(raw.drop(1));require(s.matches(Regex("""(?:[1-9][0-9]*|[1-9][0-9]{0,2}(?:,[0-9]{3})+|[1-9][0-9]?(?:,[0-9]{2})*,[0-9]{3})""")))
        return s.replace(",","").toLong()
    }
    private fun count(raw:String):Int {
        require(raw.endsWith(" জন"));val n=latin(raw.removeSuffix(" জন"))
        require(n.matches(Regex("[1-9][0-9]*")));return n.toInt()
    }

    fun choices(doc:Document,cards:List<Element>):Map<Element,CampaignChoice> {
        if(doc.location()!=Site.SCHOLARSHIP) return emptyMap()
        val all=cards.flatMap { it.select("a.sch-card__cta[href]").mapNotNull { a->url(a.attr("href")) } }.groupingBy { it }.eachCount()
        val titles=cards.flatMap { it.select(".gift-card__title").map { t->t.text() } }.groupingBy { it }.eachCount()
        return cards.mapNotNull { card -> runCatching {
            val link=card.one("a.sch-card__cta[href]");require(link.plain()=="স্কলারশিপ দিন")
            val destination=checkNotNull(url(link.attr("href")));require(all[destination]==1)
            val title=card.one(".gift-card__title").plain();require(title.isNotBlank() && titles[title]==1)
            val price=card.one(".sch-card__price");val p=price.children()
            require(price.ownText().isEmpty() && p.size==2 && p.all { it.normalName()=="span" } && p[0].plain()=="একজনের স্কলারশিপ" && p[0].hasClass("sch-price-label"))
            val share=card.one(".sch-share").plain()
            val match=Regex("বাকি (৳[^ ]+) দেবে সীরাহ পড়ি").matchEntire(share) ?: error("Unknown publisher share")
            card to CampaignChoice(destination,title,money(p[1].plain()),money(match.groupValues[1]))
        }.getOrNull() }.toMap()
    }

    fun load(choice:CampaignChoice,shelf:()->DiscoveryInfo={PublicDiscovery.load(Site.SCHOLARSHIP)},read:(String)->Document=::fetch):CountPreview {
        require(url(choice.url)==choice.url)
        val fresh=shelf();require(fresh.route==Site.SCHOLARSHIP && fresh.cards.mapNotNull { it.campaign }.singleOrNull { it.url==choice.url }==choice)
        return parse(choice,read(choice.url))
    }
    private fun fetch(url:String):Document {
        require(CampaignCounts.url(url)==url)
        val r=Jsoup.connect(url).header("Cache-Control","no-cache").userAgent("Seerahpori Study Android (public reader)")
            .timeout(15000).maxBodySize(2_000_000).followRedirects(false).execute()
        require(r.statusCode()==200 && r.url().toString()==url && r.contentType()?.startsWith("text/html",true)==true);return r.parse()
    }
    fun parse(choice:CampaignChoice,doc:Document):CountPreview {
        require(url(choice.url)==choice.url && doc.location()==choice.url && choice.donor>0 && choice.publisher>0)
        require(url(doc.select("head link[rel~=^canonical$]").single().attr("href"))==choice.url)
        val main=doc.one("main")
        require(main.one(layouts.getValue(choice.url.substringAfterLast('/'))).plain()==choice.title)
        val give=main.one("#give");val group=give.one(".pkg-list[role=group]")
        val buttons=group.children()
        val counts=buttons.map { b->
            require(b.normalName()=="button" && b.hasClass("pkg") && b.attr("type")=="button" &&
                !b.hasAttr("disabled") && !b.attr("aria-disabled").equals("true",true) && b.visible())
            val n=count(b.one(".pkg__people").plain())
            require(b.attr("aria-pressed")==if(n==1) "true" else "false")
            require(money(b.one(".pkg__price").plain())==Math.multiplyExact(choice.donor,n.toLong()))
            n
        }
        require(counts==listOf(1,5,10,25,50,100))
        val plan=CountPreview(choice,counts);require(counts.all { plan.totals(it)!=null })
        val rows=give.one("dl.pkg-sum").children()
        require(rows.size==4 && rows.all { it.visible() && it.normalName()=="div" && it.children().map { e->e.normalName() }==listOf("dt","dd") })
        require(rows.map { it.one("dt").plain() }==listOf("একজনের জন্য আপনার অংশ","কতজন","সীরাহ পড়ি দেবে","আপনি দেবেন"))
        require(money(rows[0].one("dd").plain())==choice.donor && count(rows[1].one("dd").plain())==1 &&
            money(rows[2].one("dd").plain())==choice.publisher && rows[3].hasClass("pkg-sum__total"))
        val total=rows[3].one("dd")
        require(total.children().all { it.normalName()=="small" && it.plain().startsWith("≈ $") } && money(total.ownText())==choice.donor)
        return plan.copy(faq=CampaignQuestions.read(choice,main))
    }
}
