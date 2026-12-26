package dev.mh.seerahpori

import org.jsoup.nodes.Element
import java.text.Normalizer

/** Public catalog prose only. No detail fetch, membership inference, HTML rendering or stored snapshot. */
internal object PublicCardSummaries {
    private val spaces=Regex("[\\s\\p{Z}]+")
    private fun equivalent(text:String)=Normalizer.normalize(text.trim().replace(spaces," "),Normalizer.Form.NFC)
    private val inlineHidden=Regex("""(?:^|;)\s*(?:display\s*:\s*none|visibility\s*:\s*(?:hidden|collapse)|content-visibility\s*:\s*hidden)\s*(?:!\s*important\s*)?(?:;|$)""",RegexOption.IGNORE_CASE)
    private fun Element.hidden()=hasAttr("hidden") || attr("aria-hidden").trim().equals("true",ignoreCase=true) ||
        (hasAttr("style") && inlineHidden.containsMatchIn(attr("style")))
    private fun Element.direct(cssClass:String)=children().filter { it.hasClass(cssClass) }

    // Break only between complete, space-separated words. In particular do not cut a Bengali
    // vowel sign/virama sequence, surrogate pair or joined emoji at an arbitrary UTF-16 index.
    // A single unusually long first word has no compact preview; the full disclosure still works.
    private fun bounded(text:String,limit:Int):String {
        if(text.length<=limit) return text
        val split=text.lastIndexOf(' ',limit-1)
        return if(split>0) text.substring(0,split)+"…" else ""
    }
    fun compact(text:String):String=bounded(text,120)

    fun read(article:Element,course:PublicCourse):String {
        if(article.hidden() || article.parents().any { it.hidden() }) return ""
        val wrapper=if(!course.bundle) article else article.direct("course-card__link").singleOrNull()
            ?.takeIf { !it.hidden() && it.normalName()=="a" && PublicCourseRoutes.detail(it.attr("href"))==course.url }
            ?: return ""
        val body=wrapper.direct("course-card__body").singleOrNull()?.takeUnless { it.hidden() } ?: return ""
        val heading=body.direct("course-card__title").singleOrNull()?.takeUnless { it.hidden() } ?: return ""
        if(heading.text()!=course.title || (!course.bundle && heading.select("a[href]").singleOrNull()
            ?.let { !it.hidden() && PublicCourseRoutes.detail(it.attr("href"))==course.url }!=true)) return ""
        val paragraphs=body.direct("course-card__desc").filter { it.normalName()=="p" && !it.hidden() }
        val copies=paragraphs.mapNotNull { paragraph ->
            val copy=paragraph.clone()
            copy.select("script, style, template, noscript").remove()
            copy.select("[hidden], [aria-hidden], [style]").filter { it.hidden() }.forEach { it.remove() }
            // If the publisher replaces prose with a control, do not mislabel its caption as a description.
            if(copy.select("a, button, input, select, textarea, form, iframe, img, svg, audio, video").isNotEmpty()) return ""
            copy.text().trim().replace(spaces," ").takeIf { it.isNotEmpty() }
        }.distinctBy(::equivalent)
        val text=copies.singleOrNull() ?: return ""
        val key=equivalent(text)
        if(listOf(course.title,course.category,course.price,course.original,course.offer,course.bundleCount)
            .any { equivalent(it)==key }) return ""
        return bounded(text,4096)
    }
}
