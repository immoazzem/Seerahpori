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
                      val price:String,val original:String,val discount:String)
data class BookPrice(val label:String,val price:String,val original:String)
data class PublicBookDetail(val url:String,val title:String,val author:String,val publisher:String,
                            val formats:List<String>,val info:List<String>,val prices:List<BookPrice>,
                            val contents:List<String>)

private fun Element.publicText(css:String,limit:Int=240)=selectFirst(css)?.text()?.trim()?.take(limit).orEmpty()
private fun Element.publicTexts(css:String)=select(css).map { it.text().trim().take(240) }.filter { it.isNotBlank() }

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

    fun list(doc:Document):List<PublicBook> {
        val cards=doc.select("main article.book-card")
        val books=cards.mapNotNull { card ->
            val url=PublicBookRoutes.detail(card.selectFirst("a.book-card__link")?.attr("href")) ?: return@mapNotNull null
            val title=card.publicText(".book-card__title").ifBlank { return@mapNotNull null }
            PublicBook(url,title,card.publicText(".book-card__author"),
                card.publicTexts(".book-card__formats .book-format").distinct(),
                card.publicText(".book-card__final",80),card.publicText(".book-card__original",80),
                card.publicText(".book-card__off",80))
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
        val offers=layout.select(".book-layout__side .book-price-card").mapNotNull { node ->
            val price=node.publicText(".price-card__final",80).ifBlank { return@mapNotNull null }
            BookPrice(node.publicText(".price-card__label",80),price,node.publicText(".price-card__original",80))
        }
        return PublicBookDetail(url,title,names.getOrElse(0){""},names.getOrElse(1){""},
            top.publicTexts(".book-format").distinct(),top.publicTexts(".book-meta li"),offers,
            layout.publicTexts("section.book-section .book-toc__name"))
    }

    private fun searchKey(value:String)=Normalizer.normalize(value,Normalizer.Form.NFC)
        .map { if(it in '০'..'৯') '0'+(it-'০') else it }.joinToString("").trim().lowercase(Locale.ROOT)

    fun search(books:List<PublicBook>,query:String):List<PublicBook> {
        val needle=searchKey(query)
        return if(needle.isBlank()) books else books.filter {
            searchKey(it.title+" "+it.author+" "+it.formats.joinToString(" ")).contains(needle)
        }
    }
}
