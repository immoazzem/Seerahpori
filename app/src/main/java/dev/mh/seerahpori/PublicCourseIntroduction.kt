package dev.mh.seerahpori

import java.net.URI
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** The public overview's introductory clip, never a classroom lesson or grant. Kept in memory only. */
class PublicCourseIntroduction private constructor(val course:String, internal val media:LessonVideo) {
    internal fun revalidated(detail:PublicCourseDetail):LessonVideo? {
        val fresh=detail.introduction ?: return null
        if(detail.bundle || detail.url!=course || fresh.course!=course) return null
        return fresh.media.takeIf { it.library==media.library && it.id.equals(media.id,true) }
    }
    override fun toString()="PublicCourseIntroduction(redacted)"
    companion object {
        private val flags=setOf("autoplay","preload","responsive","loop","muted")
        internal fun read(course:String,doc:Document,visible:(Element)->Boolean):PublicCourseIntroduction? {
            if(!course.startsWith(Site.CATALOG+"/") || PublicCourseRoutes.detail(course)!=course) return null
            val canon=doc.select("link[rel]").filter { it.attr("rel").split(Regex("\\s+")).any { value -> value.equals("canonical",true) } }
            // Production fetch is anonymous, exact-URL, no redirects. A canonical may corroborate
            // the response location, never override it. Don't trust a fixture with neither.
            if(doc.location().let { it.isNotEmpty() && it!=course } || canon.size>1 ||
                canon.any { it.absUrl("href")!=course } || (doc.location()!=course && canon.isEmpty())) return null
            val main=doc.select("main").singleOrNull() ?: return null
            val layout=main.children().singleOrNull { it.hasClass("container") && it.hasClass("course-layout") } ?: return null
            val body=layout.children().singleOrNull { it.hasClass("course-main") } ?: return null
            val header=body.children().singleOrNull { it.normalName()=="header" && it.hasClass("course-head") } ?: return null
            val title=header.children().singleOrNull { it.normalName()=="h1" && it.hasClass("course-head__title") }
                ?.takeIf(visible)?.text()?.takeIf { it.isNotBlank() } ?: return null
            val surface=body.children().singleOrNull { it.hasClass("course-media") && it.hasClass("course-media--video") }?.takeIf(visible) ?: return null
            val frame=surface.select("iframe,video,source,embed,object").singleOrNull()?.takeIf {
                it.parent()===surface && it.normalName()=="iframe" && visible(it) && it.attr("title").trim()==title &&
                    !it.hasAttr("srcdoc") && !it.hasAttr("data-src") && !it.hasAttr("sandbox")
            } ?: return null
            val src=frame.attr("src").trim()
            val uri=runCatching { URI(src) }.getOrNull() ?: return null
            if(uri.host!="iframe.mediadelivery.net" || uri.rawFragment!=null || uri.port!=-1 || uri.rawUserInfo!=null) return null
            val options=uri.rawQuery?.split("&").orEmpty()
            val names=options.map { it.substringBefore('=') }
            if(names.distinct().size!=names.size || names.any { it !in flags } ||
                options.any { it.substringAfter('=',"") !in setOf("true","false","0","1") }) return null
            return LessonVideo.parse(src)?.takeIf { it.token==null && it.expires==null }
                ?.let { PublicCourseIntroduction(course,it) }
        }
    }
}
