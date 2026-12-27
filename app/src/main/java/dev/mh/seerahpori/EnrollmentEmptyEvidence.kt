package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.text.Normalizer

/** A shared student-service heading, a loading shell or a dashboard summary is never a count.
 * Only accept a literal, stand-alone absence statement on the dedicated course list. Unknown
 * wording/layout is deliberately retryable; real unentitled-account markup is unverified. */
internal object EnrollmentEmptyEvidence {
    private fun visible(node:Element):Boolean=(sequenceOf(node)+node.parents().asSequence()).none { part ->
        val css=part.attr("style").lowercase().replace(Regex("\\s+"),"")
        part.tagName() in setOf("aside","footer","nav","template","noscript","script","style","form") ||
            part.hasAttr("hidden") || part.hasAttr("inert") || part.hasAttr("disabled") ||
            part.attr("aria-hidden").trim().equals("true",true) ||
            part.attr("aria-busy").trim().equals("true",true) ||
            "display:none" in css || "visibility:hidden" in css
    }
    private fun text(node:Element):String {
        val words=node.getAllElements().filter(::visible).map { it.ownText().trim() }.filter(String::isNotBlank)
        return Normalizer.normalize(words.joinToString(" ").replace(Regex("\\s+")," ").trim(),Normalizer.Form.NFC)
    }
    fun confirmed(doc:Document):Boolean {
        if(doc.location()!=Student.MINE) return false
        val main=doc.select("main").singleOrNull()?.takeIf { it.hasClass("dash") && visible(it) } ?: return false
        if(main.ownText().isNotBlank() || main.selectFirst(".my-course")!=null) return false
        val head=main.select("header.my-courses__head").singleOrNull() ?: return false
        val heading=main.select("h1").singleOrNull()?.takeIf { it.closest("header")===head && visible(it) } ?: return false
        val notice=main.select(".my-courses__empty").singleOrNull() ?: return false
        if(main.children().filter(::visible)!=listOf(head,notice) || head.parent()!==main || notice.parent()!==main) return false
        // A filtered view, another action, or optimistic placeholder is not an authoritative zero.
        if(main.selectFirst("form, button, input, select, textarea, a[href], [role=tab], [role=tablist], [role=button]")!=null) return false
        val courseHeading=Normalizer.normalize("আমার কোর্স",Normalizer.Form.NFC)
        return text(head)==courseHeading && text(heading)==courseHeading &&
            text(notice).removeSuffix("।")==Normalizer.normalize("কোনো কোর্স নেই",Normalizer.Form.NFC)
    }
}
