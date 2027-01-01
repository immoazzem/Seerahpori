package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URI
import java.text.Normalizer
import java.util.Locale

/** Public discovery is deliberately separate from the authenticated reader and its cookies. */
object PublicBookRoutes {
    private val slug=Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,127}")
    private val reserved=setOf("checkout","claim","purchase","buy","payment","login","logout",
        "account","dashboard","orders","callback","verify","download","read","auth","register")
    fun detail(raw:String?):String? {
        if(raw.isNullOrBlank() || raw.startsWith("//") || raw.any { it<=' ' || it=='\\' }) return null
        val link=if(raw.startsWith('/')) Site.ROOT+raw else raw
        if(!Site.trusted(link)) return null
        val u=runCatching { URI(link) }.getOrNull() ?: return null
        if(u.port!=-1 || u.rawQuery!=null || u.rawFragment!=null) return null
        val path=u.rawPath ?: return null
        if(!path.startsWith("/books/")) return null
        val id=path.removePrefix("/books/")
        if(!slug.matches(id) || id.lowercase(Locale.ROOT) in reserved) return null
        return Site.BOOKS+"/"+id
    }
    fun allowed(url:String)=url==Site.BOOKS || detail(url)==url
}

data class PublicBook(val url:String,val title:String,val author:String,val formats:List<String>,
                      val price:String,val original:String,val discount:String,val subtitle:String="")
data class PublicBookShelf(val books:List<PublicBook>,val intro:String?)
data class BookPrice(val label:String,val price:String,val original:String,
                     val savings:String="",val accessNote:String="",val couponPrompt:Boolean=false,val freeSummary:Boolean=false)
data class BookOfferNotice(val formats:List<String>,val lines:List<String>)
data class BookFact(val label:String,val value:String)
data class BookInfoSection(val id:String,val heading:String,val lines:List<String>,val facts:List<BookFact>)
data class PublicRelatedBook(val url:String,val title:String,val author:String,val price:String,val original:String,val discount:String)
data class PublicRelatedShelf(val heading:String,val books:List<PublicRelatedBook>)
data class PublicBookDetail(val url:String,val title:String,val author:String,val publisher:String,
                            val formats:List<String>,val info:List<String>,val prices:List<BookPrice>,
                            val contents:List<String>,val subtitle:String="",val sections:List<BookInfoSection> = emptyList(),
                            val related:PublicRelatedShelf?=null,val offerNotices:List<BookOfferNotice> = emptyList(),
                            val contentsDisclosure:BookContentsDisclosure?=null)

private fun Element.publicText(css:String,limit:Int=240)=selectFirst(css)?.text()?.trim()?.take(limit).orEmpty()
private fun Element.publicTexts(css:String)=select(css).map { it.text().trim().take(240) }.filter { it.isNotBlank() }

// Presentation metadata only: never inspect an order form, reader or account panel.
private val nonEditorial="script, style, svg, button, form, input, select, textarea, [hidden], [aria-hidden=true], template, noscript"
private fun Element?.editorialText():String {
    val node=this ?: return ""
    if(node.`is`(nonEditorial) || node.parents().any { it.`is`(nonEditorial) }) return ""
    val copy=node.clone()
    copy.select(nonEditorial).remove()
    return copy.text().trim()
}

// These are presentational statements in the public bookstore, never transaction or account data.
// A note belongs only to its own visible format. Trust bullets sit one level above the buy
// group(s) and must not be relabelled as free shipping, paid access, or a personal entitlement.
private val nonOfferText="$nonEditorial, a, [inert]"
private fun Element.offerVisible()=!`is`(nonOfferText) && parents().none { it.`is`(nonOfferText) }
private fun Element?.offerText():String {
    if(this==null || !offerVisible()) return ""
    return clone().also { it.select(nonOfferText).remove() }.text().trim()
}
private fun Element.directOffer(css:String)=children().filter { it.`is`(css) && it.offerVisible() }.singleOrNull()
// Only the published closed coupon question for THIS format, not a coupon, code or discount.
private fun bookCouponPrompt(group:Element):Boolean {
    if(!group.`is`("div.book-buy")) return false
    val coupon=group.directOffer("div.enroll")?.directOffer("div.enroll__coupon") ?: return false
    val button=coupon.children().singleOrNull() ?: return false
    if(!button.`is`("button.coupon__toggle[type=button]") ||
        button.`is`("[hidden], [disabled], [aria-disabled=true], [aria-hidden=true], [inert]") ||
        button.parents().any { it.`is`("[aria-disabled=true], fieldset[disabled]") }) return false
    val visible=button.clone().also { copy -> copy.select(nonOfferText).filter { it !== copy }.forEach { it.remove() } }
    return visible.text().trim()=="কুপন কোড আছে?"
}

private fun publicOffers(url:String,layout:Element):Pair<List<BookPrice>,List<BookOfferNotice>> {
    val prices=mutableListOf<BookPrice>()
    val notices=mutableListOf<BookOfferNotice>()
    val side=layout.directOffer("aside.book-layout__side") ?: return prices to notices
    for(card in side.children().filter { it.`is`(".book-price-card") && it.offerVisible() }) {
        val groups=card.children().filter { it.`is`("div.book-buy") }
        val cardPrices=(if(groups.isEmpty()) listOf(card) else groups.filter { it.offerVisible() }).mapNotNull { group ->
            val row=group.directOffer(".price-card__price") ?: group
            val current=row.directOffer(".price-card__final").offerText()
            if(current.isBlank()) return@mapNotNull null
            val note=group.directOffer("div.enroll")?.directOffer("p.enroll__note").offerText()
            BookPrice(group.directOffer(".price-card__label").offerText(),current,
                row.directOffer(".price-card__original").offerText(), group.directOffer("p.price-card__save").offerText(),note,bookCouponPrompt(group),
                FreeBookSummary.advertised(url,group,current))
        }
        prices+=cardPrices
        val lines=card.directOffer("ul.book-trust")?.children().orEmpty().filter { it.normalName()=="li" }
            .map { it.offerText() }.filter { it.isNotEmpty() }
        if(cardPrices.isNotEmpty() && lines.isNotEmpty()) {
            notices+=BookOfferNotice(cardPrices.map { it.label }.filter { it.isNotEmpty() },lines)
        }
    }
    return prices to notices
}

private fun publicInfoSections(layout:Element):List<BookInfoSection> {
    val body=layout.select(".book-layout__body").singleOrNull() ?: return emptyList()
    val eligible=body.children().filter { it.`is`("section.book-section[aria-labelledby]") }
    val known=setOf("about-heading","highlights-heading","author-heading","specs-heading")
    return eligible.mapNotNull { section ->
        val id=section.attr("aria-labelledby")
        if(id !in known || eligible.count { it.attr("aria-labelledby")==id }!=1) return@mapNotNull null
        val heading=section.children().singleOrNull { it.`is`("h2.book-section__title") && it.id()==id }.editorialText()
        if(heading.isBlank()) return@mapNotNull null
        val rows=when(id) {
            "about-heading" -> section.children().filter { it.`is`("p.book-section__text") }
            "highlights-heading" -> section.children().singleOrNull { it.`is`("ul.book-highlights") }
                ?.children()?.filter { it.normalName()=="li" }.orEmpty()
            "author-heading" -> section.children().singleOrNull { it.`is`(".book-author") }
                ?.children()?.singleOrNull { it.`is`(".book-author__text") }
                ?.children()?.filter { it.`is`("p.book-author__name, p.book-section__text") }.orEmpty()
            else -> emptyList()
        }.map { it.editorialText() }.filter(String::isNotBlank)
        val facts=if(id!="specs-heading") emptyList() else
            section.children().singleOrNull { it.`is`("dl.book-specs") }?.children()?.mapNotNull { row ->
                if(row.normalName()!="div") return@mapNotNull null
                val label=row.children().singleOrNull { it.normalName()=="dt" }.editorialText()
                val value=row.children().singleOrNull { it.normalName()=="dd" }.editorialText()
                if(label.isEmpty() || value.isEmpty()) null else BookFact(label,value)
            }.orEmpty()
        if(rows.isEmpty() && facts.isEmpty()) null else BookInfoSection(id,heading,rows,facts)
    }
}

/** Only follow explicit, visible native product cards from the official related-books shelf.
 * Never crawl generic links, checkout buttons, book-reader content or media assets. */
private fun publicRelatedShelf(ownUrl:String,doc:Document):PublicRelatedShelf? {
    val shelf=doc.select("main > section.more-books[aria-labelledby=more-books-heading]").singleOrNull()
        ?.children()?.singleOrNull { it.`is`("div.container") } ?: return null
    val heading=shelf.children().singleOrNull { it.`is`(".more-books__head") }
        ?.children()?.singleOrNull { it.`is`("h2.more-books__title#more-books-heading") }.editorialText()
    if(heading.isEmpty()) return null
    val list=shelf.children().singleOrNull { it.`is`("ul.more-books__shelf") } ?: return null
    val cards=list.children().filter { it.`is`("li.more-books__item") }.mapNotNull { row ->
        val link=row.children().singleOrNull { it.`is`("a.more-books__link[href]") } ?: return@mapNotNull null
        val url=PublicBookRoutes.detail(link.attr("href")) ?: return@mapNotNull null
        if(url==ownUrl) return@mapNotNull null
        fun child(css:String)=link.children().singleOrNull { it.`is`(css) }
        val title=child(".more-books__name").editorialText()
        if(title.isEmpty()) return@mapNotNull null
        val price=child(".more-books__price")?.takeIf { it.editorialText().isNotEmpty() }
        PublicRelatedBook(url,title,child(".more-books__author").editorialText(),
            price?.ownText().orEmpty(),price?.children()?.singleOrNull { it.normalName()=="del" }.editorialText(),
            child(".more-books__stand")?.children()?.singleOrNull { it.`is`(".more-books__off") }.editorialText())
    }.distinctBy { it.url }
    return if(cards.isEmpty()) null else PublicRelatedShelf(heading,cards)
}

object PublicBooks {
    /** One new anonymous request, no CookieManager/session, mutations, redirect or resource fetch. */
    fun fetch(url:String):Document {
        require(PublicBookRoutes.allowed(url))
        val response=Jsoup.connect(url).userAgent("Seerahpori Study/0.5 public book catalog")
            .header("Accept","text/html").header("Cache-Control","no-cache")
            .followRedirects(false).timeout(18000).maxBodySize(2*1024*1024).execute()
        check(response.statusCode()==200 && response.url().toExternalForm()==url)
        check(response.contentType()?.startsWith("text/html",ignoreCase=true)==true)
        return response.parse()
    }

    /** Both parts of the shelf are read from the same anonymous response. The general
     * publisher introduction never supplies a format, availability, or term for a title. */
    fun shelf(doc:Document):PublicBookShelf {
        val books=list(doc)
        val hero=doc.select("main > section.courses-hero").singleOrNull()
        val inner=hero?.directOffer("div.container.courses-hero__inner")
        val title=inner?.directOffer("h1.courses-hero__title").offerText()
        val paragraph=inner?.directOffer("p.courses-hero__lead")
        val intro=if(title=="আমাদের বই" && paragraph!=null && paragraph.select("a,button,form,input,select,textarea").isEmpty())
            paragraph.offerText().takeIf { it.isNotBlank() && it.length<=700 } else null
        return PublicBookShelf(books,intro)
    }

    fun list(doc:Document):List<PublicBook> {
        val cards=doc.select("main article.book-card")
        val books=cards.mapNotNull { card ->
            val url=PublicBookRoutes.detail(card.selectFirst("a.book-card__link")?.attr("href")) ?: return@mapNotNull null
            val title=card.publicText(".book-card__title").ifBlank { return@mapNotNull null }
            PublicBook(url,title,card.publicText(".book-card__author"),
                card.publicTexts(".book-card__formats .book-format").distinct(),
                card.publicText(".book-card__final",80),card.publicText(".book-card__original",80),
                card.publicText(".book-card__off",80),card.select(".book-card__subtitle").singleOrNull().editorialText())
        }.distinctBy { it.url }
        // There is no verified empty-catalog marker. Unexpected pages are load errors.
        check(books.isNotEmpty())
        return books
    }

    fun detail(url:String,doc:Document):PublicBookDetail {
        require(PublicBookRoutes.detail(url)==url)
        doc.selectFirst("link[rel=canonical][href]")?.attr("href")?.let {
            check(PublicBookRoutes.detail(it)==url)
        }
        val layout=checkNotNull(doc.selectFirst("main .book-layout"))
        val top=checkNotNull(layout.selectFirst(".book-top__grid"))
        val title=top.publicText(".book-top__title")
        check(title.isNotBlank())
        val names=top.publicTexts(".book-byline__name")
        val (offers,notices)=publicOffers(url,layout)
        val (preview,more)=publicBookContents(layout)
        return PublicBookDetail(url,title,names.getOrElse(0){""},names.getOrElse(1){""},
            top.publicTexts(".book-format").distinct(),top.publicTexts(".book-meta li"),offers,
            preview,
            top.select(".book-top__info > p.book-top__subtitle").singleOrNull().editorialText(),publicInfoSections(layout),publicRelatedShelf(url,doc),notices,more)
    }

    private fun searchKey(value:String)=Normalizer.normalize(value,Normalizer.Form.NFC)
        .map { if(it in '০'..'৯') '0'+(it-'০') else it }.joinToString("").trim().lowercase(Locale.ROOT)

    fun search(books:List<PublicBook>,query:String):List<PublicBook> {
        val needle=searchKey(query)
        return if(needle.isBlank()) books else books.filter {
            searchKey(it.title+" "+it.subtitle+" "+it.author+" "+it.formats.joinToString(" ")).contains(needle)
        }
    }
}
