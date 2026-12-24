package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

data class PublicFaq(val question:String,val answer:String)
data class PointSection(val title:String,val items:List<String>)
data class PublicLesson(val title:String,val number:String,val free:Boolean,val preview:String?)
data class PublicModule(val title:String,val meta:String,val lessons:List<PublicLesson>)
data class BundleEntry(val title:String,val price:String,val meta:String,val url:String?)
data class PublicCourseDetail(val url:String,val title:String,val bundle:Boolean,val category:String="",val description:String="",val instructor:String="",val designation:String="",val stats:List<String> = emptyList(),val points:List<PointSection> = emptyList(),val modules:List<PublicModule> = emptyList(),val included:List<BundleEntry> = emptyList(),val faq:List<PublicFaq> = emptyList(),val price:String="",val original:String="",val savings:String="",val bonus:List<String> = emptyList(),val relatedBundle:String?=null)
data class PublicHelpInfo(val faq:List<PublicFaq>,val phone:String,val address:String, val support:List<PublicSupportAction> = emptyList())

private fun Element.readText(css:String,limit:Int=240)=selectFirst(css)?.text()?.trim()?.take(limit).orEmpty()
private fun Element.readTexts(css:String,limit:Int=240)=select(css).map { it.text().trim().take(limit) }.filter { it.isNotBlank() }
private fun Element.readFaq(item:String,question:String,answer:String)=select(item).mapNotNull {
    val q=it.readText(question); val a=it.readText(answer,1000)
    if(q.isBlank() || a.isBlank()) null else PublicFaq(q,a)
}

private fun publicGet(url:String):Document {
    val reply=Jsoup.connect(url).userAgent("Seerahpori Study/0.5 public discovery")
        .header("Accept","text/html").header("Cache-Control","no-cache")
        .followRedirects(false).timeout(18000).maxBodySize(2*1024*1024).execute()
    check(reply.statusCode()==200 && reply.url().toExternalForm()==url)
    check(reply.contentType()?.startsWith("text/html",ignoreCase=true)==true)
    return reply.parse()
}

object PublicCourseDetails {
    fun fetch(url:String):Document {
        require(PublicCourseRoutes.detail(url)==url)
        return publicGet(url)
    }

    /** Only existing app-supported public previews, advertised as free by this same course.
     * Unknown URLs stay outline metadata; they are never passed to the player.
     */
    private fun knownPreview(raw:String,courseUrl:String):String? {
        val target=if(raw.startsWith('/') && !raw.startsWith("//")) Site.ROOT+raw else raw
        val course=courses.firstOrNull { it.url==courseUrl } ?: return null
        return course.samples.firstOrNull { course.preview(it)==target }?.let { course.preview(it) }
    }

    fun parse(url:String,doc:Document):PublicCourseDetail {
        require(PublicCourseRoutes.detail(url)==url)
        doc.selectFirst("link[rel=canonical][href]")?.attr("href")?.let {
            check(PublicCourseRoutes.detail(it)==url)
        }
        val main=checkNotNull(doc.selectFirst("main"))
        val title=main.readText(".course-head__title")
        check(title.isNotBlank())
        val bundle=url.startsWith(Site.ROOT+"/bundles/")
        val points=main.select("section.course-block.course-points").mapNotNull { node ->
            val heading=node.readText(".course-block__title")
            val rows=node.readTexts(".course-points__item")
            if(heading.isBlank() || rows.isEmpty()) null else PointSection(heading,rows)
        }
        val modules=if(bundle) emptyList() else main.select("details.curriculum__module").mapNotNull { node ->
            val heading=node.readText(".curriculum__title").ifBlank { return@mapNotNull null }
            val lessons=node.select("li.curriculum__lesson").mapNotNull lesson@{ item ->
                val label=item.readText(".curriculum__lesson-title").ifBlank { return@lesson null }
                val free=item.hasClass("is-free")
                val preview=if(free) knownPreview(item.selectFirst("a.curriculum__watch")?.attr("href").orEmpty(),url) else null
                PublicLesson(label,item.readText(".curriculum__lesson-no",80),free,preview)
            }
            PublicModule(heading,node.readText(".curriculum__meta",120),lessons)
        }
        val included=if(!bundle) emptyList() else main.select("a.bundle-course__link,a.bundle-book").mapNotNull { node ->
            val course=node.hasClass("bundle-course__link")
            val prefix=if(course) ".bundle-course__" else ".bundle-book__"
            val label=node.readText(prefix+"title").ifBlank { return@mapNotNull null }
            val raw=node.attr("href")
            val link=if(course) PublicCampaign.fromBundle(url,raw) ?: PublicCourseRoutes.detail(raw)?.takeIf { it.startsWith(Site.CATALOG+"/") }
                else PublicBookRoutes.detail(raw)
            BundleEntry(label,node.readText(prefix+"price",80),node.readText(prefix+"lessons",80),link)
        }
        val card=main.selectFirst(".price-card")
        val related=card?.selectFirst("a.price-card__bundle")?.attr("href")
            ?.let(PublicCourseRoutes::detail)?.takeIf { it.startsWith(Site.ROOT+"/bundles/") }
        return PublicCourseDetail(url,title,bundle,main.readText(".course-head__category",80),
            main.readText(".course-head__desc",600),main.readText(".instructor__name"),
            main.readText(".instructor__designation"),main.readTexts(".curriculum-stats li",120),
            points,modules,included,main.readFaq("details.faq__item",".faq__question",".faq__answer"),
            card?.readText(".price-card__final",80).orEmpty(),card?.readText(".price-card__original",80).orEmpty(),
            card?.readText(".price-card__save",160).orEmpty(),card?.readTexts(".price-card__features li").orEmpty(),related)
    }
}

object PublicHelp {
    const val ROOT=Site.ROOT+"/"
    fun fetch():Document=publicGet(ROOT)
    fun parse(doc:Document):PublicHelpInfo {
        val main=checkNotNull(doc.selectFirst("main"))
        val faq=main.readFaq("details.home-faq__item",".home-faq__q",".home-faq__a")
        val phone=main.select("section.contact-cta a.contact-cta__value[href]").map { it.attr("href") }
            .firstOrNull { Regex("tel:\\+?[0-9]{7,16}").matches(it) }?.removePrefix("tel:").orEmpty()
        val address=main.readText("section.contact-cta .contact-cta__address",400)
        check(faq.isNotEmpty() || phone.isNotBlank() || address.isNotBlank())
        return PublicHelpInfo(faq,phone,address,PublicSupportRoutes.actions(main))
    }
}
