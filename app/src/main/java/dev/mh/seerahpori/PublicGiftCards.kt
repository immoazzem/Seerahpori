package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** Snapshot of public display data; deliberately excludes checkout identifiers and the greeting. */
data class PublicGiftChoice(val slug:String,val title:String,val price:String,val previous:String)
internal data class GiftCardTemplate(val choice:PublicGiftChoice,val kind:String,val salutation:String,
    val from:String,val placeholder:String,val limit:Int)

/** Anonymous GET-only reader. The public gift list and the selected offer must independently agree. */
internal object PublicGiftCards {
    private val slug=Regex("[a-z0-9]+(?:-[a-z0-9]+)*")
    private val id="[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"
    private val route=Regex("/gift/checkout\\?offer="+id)
    private val currency=Regex("৳\\s*(?:[0-9০-৯]+|[0-9০-৯]{1,3}(?:,[0-9০-৯]{3})+|[0-9০-৯]{1,2}(?:,[0-9০-৯]{2})*,[0-9০-৯]{3})")
    private val hiddenStyle=Regex("""(?:^|;)\s*(?:display\s*:\s*none|visibility\s*:\s*(?:hidden|collapse)|content-visibility\s*:\s*hidden)\s*(?:!\s*important\s*)?(?:;|$)""",RegexOption.IGNORE_CASE)
    private fun Element.shown()=(sequenceOf(this)+parents().asSequence()).none {
        it.hasAttr("hidden") || it.hasAttr("inert") || it.attr("aria-hidden").trim().equals("true",true) ||
            hiddenStyle.containsMatchIn(it.attr("style"))
    }
    private fun Element.one(css:String)=select(css).single().also { require(it.shown()) }
    private fun Element.plain(max:Int=250):String {
        require(shown() && children().isEmpty())
        return text().also { require(it.isNotBlank() && it.length<=max) }
    }
    private fun money(text:String):String?=text.takeIf { it.length<=36 && currency.matches(it) }
        ?.filter { it!='৳' && it!=',' && !it.isWhitespace() }?.map { it.digitToInt() }?.joinToString("")
    private fun relative(raw:String)=raw.removePrefix(Site.ROOT)
    private fun dest(raw:String)=relative(raw).takeIf(route::matches)?.let {Site.ROOT+it}
    private data class Target(val choice:PublicGiftChoice,val url:String)
    private fun candidate(card:Element):Target?=runCatching {
        val body=card.one(".gift-offer__body")
        val foot=body.one(".gift-offer__foot")
        require(body.one(".gift-tag").plain()=="কোর্স")
        val title=body.one(".gift-offer__title").plain()
        val more=foot.one("a.gift-offer__more[href]")
        val cta=body.one("a.gift-offer__cta[href]")
        require(foot.parent()==body && cta.parent()==body)
        require(more.text()=="বিস্তারিত দেখুন" && cta.text()=="এখনই উপহার দিন" &&
            !more.attr("aria-disabled").equals("true",true) && !cta.attr("aria-disabled").equals("true",true))
        val path=relative(more.attr("href"));require(path.startsWith("/courses/"))
        val key=path.removePrefix("/courses/");require(key.length in 1..100 && slug.matches(key))
        val current=foot.one(".gift-price__now").plain(36);require(money(current)!=null)
        val old=foot.select(".gift-price__was");require(old.size<=1)
        val before=old.singleOrNull()?.plain(36).orEmpty();require(before.isEmpty() || money(before)!=null)
        Target(PublicGiftChoice(key,title,current,before),checkNotNull(dest(cta.attr("href"))))
    }.getOrNull()
    /** Read only the course-details action, independently of the recipient card or its checkout action. */
    fun courseLinks(doc:Document):Map<Element,GiftCourseLink> {
        if(doc.location()!=Site.GIFT) return emptyMap()
        val main=doc.select("main").singleOrNull() ?: return emptyMap()
        val cards=main.select("article.gift-offer")
        if(cards.size !in 1..100) return emptyMap()
        fun course(raw:String)=PublicCourseRoutes.detail(raw)?.takeIf { canonical ->
            canonical.startsWith(Site.CATALOG+"/") && (raw==canonical || raw==canonical.removePrefix(Site.ROOT))
        }
        val mentions=cards.flatMap { card -> card.select("a.gift-offer__more[href]").mapNotNull { course(it.attr("href")) } }
            .groupingBy { it }.eachCount()
        return cards.mapNotNull { card ->
            val link=runCatching {
                val body=card.one(".gift-offer__body").also { require(it.parent()===card) }
                val title=body.one("h3.gift-offer__title").also { require(it.parent()===body) }.plain()
                require(body.one(".gift-tag").also { require(it.parent()===body) }.plain()=="কোর্স")
                val foot=body.one(".gift-offer__foot").also { require(it.parent()===body) }
                val more=card.one("a.gift-offer__more[href]")
                require(more.parent()===foot && more.ownText()=="বিস্তারিত দেখুন" && more.text()==more.ownText())
                require(!more.hasAttr("download") && !more.hasAttr("onclick") &&
                    (sequenceOf(more)+more.parents().asSequence()).none { node ->
                        node.hasAttr("disabled") || node.attr("aria-disabled").trim().equals("true",true) ||
                            node.normalName() in setOf("form","button","template","noscript")
                    })
                val url=checkNotNull(course(more.attr("href")))
                require(mentions[url]==1)
                GiftCourseLink(url,title)
            }.getOrNull()
            link?.let { card to it }
        }.toMap()
    }

    private fun targets(doc:Document):Map<Element,Target> {
        if(doc.location()!=Site.GIFT) return emptyMap()
        val cards=doc.one("main").select("article.gift-offer")
        require(cards.size in 1..100)
        val found=cards.mapNotNull { el -> candidate(el)?.let { el to it } }
        val bySlug=found.groupingBy { it.second.choice.slug }.eachCount()
        val byTarget=found.groupingBy { it.second.url }.eachCount()
        return found.filter { (_,t)->bySlug[t.choice.slug]==1 && byTarget[t.url]==1 }.toMap()
    }
    fun choices(doc:Document):Map<Element,PublicGiftChoice> = targets(doc).mapValues {it.value.choice}

    fun load(choice:PublicGiftChoice,shelf:()->Document={PublicDiscovery.fetch(Site.GIFT)},
        read:(String)->Document=::get):GiftCardTemplate {
        require(choice.slug.length in 1..100 && slug.matches(choice.slug))
        val live=targets(shelf()).values.singleOrNull { it.choice==choice } ?: error("Gift offer is no longer listed as selected")
        val page=read(live.url)
        require(page.location()==live.url)
        val main=page.one("main")
        require(main.one("a.checkout__back[href]").attr("href")=="/gift")
        val input=main.one("textarea#gift-note[name=note][maxlength]")
        require(input.childNodeSize()==0 && !input.hasAttr("readonly") && !input.hasAttr("disabled") &&
            !input.attr("aria-disabled").equals("true",true) && input.parents().none {it.normalName()=="fieldset" && it.hasAttr("disabled")})
        val max=input.attr("maxlength").toIntOrNull()
        require(max==300) { "Unverified greeting limit" }
        val field=checkNotNull(input.parent()).also { require(it.hasClass("checkout-field")) }
        require(field.one("label[for=gift-note]").plain()=="শুভেচ্ছা বার্তা (ঐচ্ছিক)" &&
            field.one(".checkout-field__hint").plain()=="০/৩০০")
        val card=main.one("aside.gift-preview").one(".gift-preview__card")
        val kind=card.one(".gift-preview__product .gift-preview__info > small").plain()
        require(kind=="কোর্স" && card.one(".gift-preview__product .gift-preview__info > strong").plain()==choice.title)
        val to=card.one(".gift-preview__to").plain();val from=card.one(".gift-preview__from").plain()
        require(to=="আসসালামু আলাইকুম," && from=="আপনার জন্য একটি উপহার")
        val note=card.one(".gift-preview__note");require(note.hasClass("is-empty"))
        val placeholder=note.plain()
        val prices=card.one("dl.gift-preview__price")
        require(prices.one("dt").plain()=="উপহার মূল্য")
        val dd=prices.one("dd");require(dd.children().all {it.normalName()=="del"})
        val was=dd.children().also {require(it.size<=1)}.singleOrNull()?.plain(36).orEmpty()
        require(money(dd.ownText())==money(choice.price) && (was.isEmpty()==choice.previous.isEmpty()) &&
            money(was)==money(choice.previous))
        return GiftCardTemplate(choice,kind,to,from,placeholder,300)
    }

    private fun get(url:String):Document {
        require(dest(url)==url)
        val r=Jsoup.connect(url).userAgent("Seerahpori Study Android (public gift preview)")
            .header("Accept","text/html").header("Cache-Control","no-cache")
            .followRedirects(false).timeout(15000).maxBodySize(2_000_000).execute()
        require(r.statusCode()==200 && r.url().toExternalForm()==url && r.contentType()?.startsWith("text/html",true)==true)
        return r.parse()
    }

    /** HTML textarea limits use UTF-16 units. Normalize pasted line endings; never cut an emoji in half. */
    fun limit(value:String,max:Int,previous:String=""):String {
        require(max in 1..300)
        val s=value.replace("\r\n","\n").replace('\r','\n')
        if(s.length<=max) return s
        // Accept only the fitting part of the changed run, not a prefix of the whole
        // field: typing near its start must never remove an unchanged ending.
        val old=previous.takeIf { it.length<=max }.orEmpty()
        fun insidePair(text:String,at:Int)=at in 1 until text.length &&
            text[at-1].isHighSurrogate() && text[at].isLowSurrogate()
        var prefix=s.commonPrefixWith(old).length
        if(insidePair(s,prefix) || insidePair(old,prefix)) prefix--
        var suffix=0
        while(suffix<old.length-prefix && suffix<s.length-prefix &&
            old[old.lastIndex-suffix]==s[s.lastIndex-suffix]) suffix++
        if(insidePair(s,s.length-suffix) || insidePair(old,old.length-suffix)) suffix--
        var cut=max-suffix
        if(insidePair(s,cut)) cut--
        return s.substring(0,cut)+s.takeLast(suffix)
    }
}
