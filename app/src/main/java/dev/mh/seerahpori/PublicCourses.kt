package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URI
import java.text.Normalizer
import java.util.Locale

/** Read-only public course and bundle discovery; never checkout or account URLs. */
object PublicCourseRoutes {
    private val slug=Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,127}")
    private val reserved=setOf("checkout","claim","purchase","buy","payment","login","logout",
        "account","dashboard","orders","callback","verify","download","read","auth","register","preview")
    fun detail(raw:String?):String? {
        if(raw.isNullOrBlank() || raw.startsWith("//") || raw.any { it<=' ' || it=='\\' }) return null
        val link=if(raw.startsWith('/')) Site.ROOT+raw else raw
        if(!Site.trusted(link)) return null
        val u=runCatching { URI(link) }.getOrNull() ?: return null
        if(u.port!=-1 || u.rawQuery!=null || u.rawFragment!=null) return null
        val path=u.rawPath ?: return null
        val parts=path.removePrefix("/").split("/")
        if(parts.size!=2 || parts[0] !in setOf("courses","bundles")) return null
        val id=parts[1]
        if(!slug.matches(id) || id.lowercase(Locale.ROOT) in reserved) return null
        return Site.ROOT+"/"+parts[0]+"/"+id
    }
}

data class PublicCourse(val url:String,val title:String,val category:String,val price:String,
                        val original:String,val offer:String,val bundle:Boolean,val bundleCount:String)

private fun Element.courseText(css:String,limit:Int=240)=selectFirst(css)?.text()?.trim()?.take(limit).orEmpty()

object PublicCourses {
    /** A fresh anonymous GET of the exact catalog; no account cookies, redirects or form actions. */
    fun fetch(url:String):Document {
        require(url==Site.CATALOG)
        val response=Jsoup.connect(url).userAgent("Seerahpori Study/0.5 public course catalog")
            .header("Accept","text/html").header("Cache-Control","no-cache")
            .followRedirects(false).timeout(18000).maxBodySize(2*1024*1024).execute()
        check(response.statusCode()==200 && response.url().toExternalForm()==url)
        check(response.contentType()?.startsWith("text/html",ignoreCase=true)==true)
        return response.parse()
    }

    fun list(doc:Document):List<PublicCourse> {
        val courses=doc.select("main section.courses article.course-card").mapNotNull { card ->
            val bundle=card.hasClass("bundle-card")
            val link=card.selectFirst(if(bundle) "a.course-card__link" else ".course-card__title a")
                ?.attr("href")
            val url=PublicCourseRoutes.detail(link) ?: return@mapNotNull null
            if(bundle != url.startsWith(Site.ROOT+"/bundles/")) return@mapNotNull null
            val title=card.courseText(".course-card__title").ifBlank { return@mapNotNull null }
            PublicCourse(url,title,card.courseText(".course-card__category",80),
                card.courseText(".course-card__final",80),card.courseText(".course-card__original",80),
                card.courseText(if(bundle) ".bundle-card__save" else ".course-card__badge",80),
                bundle,card.courseText(".bundle-card__count",80))
        }.distinctBy { it.url }
        // No verified empty-catalog marker exists; unexpected markup is a load error.
        check(courses.isNotEmpty())
        return courses
    }

    private fun searchKey(value:String)=Normalizer.normalize(value,Normalizer.Form.NFC)
        .map { if(it in '০'..'৯') '0'+(it-'০') else it }.joinToString("").trim().lowercase(Locale.ROOT)

    fun search(courses:List<PublicCourse>,query:String,category:String=""):List<PublicCourse> {
        val needle=searchKey(query)
        return courses.filter { item ->
            (category.isBlank() || item.category==category) &&
                (needle.isBlank() || searchKey(item.title+" "+item.category+" "+item.bundleCount).contains(needle))
        }
    }
}
