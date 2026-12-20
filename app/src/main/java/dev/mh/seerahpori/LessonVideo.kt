package dev.mh.seerahpori

import org.jsoup.nodes.Document
import java.net.URI
import java.net.URLDecoder

/** Provider playback parameters from the selected lesson. Keep short-lived grants in memory only. */
internal class LessonVideo private constructor(
    val library:Long, val id:String, val token:String?, val expires:Long?
) {
    override fun toString()="LessonVideo(redacted)"

    companion object {
        private val path=Regex("/embed/([0-9]{1,18})/([0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12})/?")
        private val grant=Regex("[A-Za-z0-9._~+/=-]{8,1024}")
        private fun decode(value:String)=URLDecoder.decode(value,"UTF-8")

        fun parse(url:String):LessonVideo? {
            if(url.length>4096 || !VideoState.embed(url)) return null
            return runCatching {
                val uri=URI(url)
                val match=path.matchEntire(uri.rawPath) ?: return null
                val library=match.groupValues[1].toLongOrNull()?.takeIf { it>0 } ?: return null
                val params=uri.rawQuery.orEmpty().split('&').map {
                    decode(it.substringBefore('=')).lowercase() to decode(it.substringAfter('=',""))
                }
                val tokens=params.filter { it.first=="token" }
                val dates=params.filter { it.first=="expires" }
                if(tokens.size!=dates.size || tokens.size>1) return null
                val token=tokens.singleOrNull()?.second
                val expires=dates.singleOrNull()?.second?.toLongOrNull()
                if(token!=null && (!grant.matches(token) || expires==null || expires<=0)) return null
                LessonVideo(library,match.groupValues[2],token,expires)
            }.getOrNull()
        }

        fun from(doc:Document,link:String):LessonVideo? {
            if(!Student.isMedia(link) || doc.selectFirst("#login-page-title-contact,#login-page-title")!=null) return null
            val current=doc.selectFirst("a.learn-outline__lesson.is-current[href]")
            if(current!=null && Student.lesson(current.attr("href"))!=link) return null
            val frames=doc.select(".learn-player iframe, iframe.learn-player").ifEmpty { doc.select("iframe[src]") }
            val sources=frames.flatMap { listOf(it.attr("src"),it.attr("data-src")) }
                .map { it.trim() }.filter(VideoState::embed).distinct()
            return sources.singleOrNull()?.let(::parse)
        }

        fun samePage(url:String?,link:String):Boolean {
            if(!Site.trusted(url) || !Student.isMedia(link)) return false
            val page=URI(url!!)
            val expected=URI(link)
            return page.host.equals(expected.host,true) && page.rawPath.trimEnd('/')==expected.rawPath
        }
    }
}
