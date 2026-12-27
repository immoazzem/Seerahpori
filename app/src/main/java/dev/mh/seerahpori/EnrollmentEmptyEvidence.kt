package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.text.Normalizer

internal fun visibleEnrollmentEvidence(node:Element):Boolean=(sequenceOf(node)+node.parents().asSequence()).none { part ->
    val css=part.attr("style").lowercase().replace(Regex("\\s+"),"")
    part.tagName() in setOf("aside","footer","nav","template","noscript","script","style","form") ||
        part.hasAttr("hidden") || part.hasAttr("inert") || part.hasAttr("disabled") ||
        part.attr("aria-hidden").trim().equals("true",true) ||
        part.attr("aria-busy").trim().equals("true",true) ||
        "display:none" in css || "visibility:hidden" in css
}

/** A shared student-service heading, a loading shell or a dashboard summary is never a count.
 * Only accept a literal, stand-alone absence statement on the dedicated course list. Unknown
 * wording/layout is deliberately retryable; real unentitled-account markup is unverified. */
internal object EnrollmentEmptyEvidence {
    private fun text(node:Element):String {
        val words=node.getAllElements().filter(::visibleEnrollmentEvidence).map { it.ownText().trim() }.filter(String::isNotBlank)
        return Normalizer.normalize(words.joinToString(" ").replace(Regex("\\s+")," ").trim(),Normalizer.Form.NFC)
    }
    private fun qualifiedView(doc:Document,main:Element):Boolean {
        // Even a dedicated URL can show just one tab or filter; an accessible label outside
        // the visible text can qualify its scope. Unknown qualifiers are not account-wide proof.
        val region=main.getAllElements().toList()+main.parents()
        if(region.any { e ->
            e.attr("role").lowercase().split(Regex("\\s+")).any { it in setOf("tab","tablist","tabpanel","combobox","listbox") } ||
                listOf("aria-label","aria-labelledby","aria-describedby","aria-details","title","data-filter","data-tab")
                    .any { e.attr(it).isNotBlank() }
        }) return true
        val ids=region.map { it.id() }.filter(String::isNotBlank).toSet()
        return ids.isNotEmpty() && doc.select("[aria-controls]").any { control ->
            control.attr("aria-controls").trim().split(Regex("\\s+")).any { it in ids }
        }
    }
    fun confirmed(doc:Document):Boolean {
        if(doc.location()!=Student.MINE) return false
        val main=doc.select("main").singleOrNull()?.takeIf { it.hasClass("dash") && visibleEnrollmentEvidence(it) } ?: return false
        if(main.ownText().isNotBlank() || main.selectFirst(".my-course")!=null || qualifiedView(doc,main)) return false
        val head=main.select("header.my-courses__head").singleOrNull() ?: return false
        val heading=main.select("h1").singleOrNull()?.takeIf { it.closest("header")===head && visibleEnrollmentEvidence(it) } ?: return false
        val notice=main.select(".my-courses__empty").singleOrNull() ?: return false
        if(main.children().filter(::visibleEnrollmentEvidence)!=listOf(head,notice) || head.parent()!==main || notice.parent()!==main) return false
        // A filtered view, another action, or optimistic placeholder is not an authoritative zero.
        if(main.selectFirst("form, button, input, select, textarea, a[href], [role=tab], [role=tablist], [role=button]")!=null) return false
        val courseHeading=Normalizer.normalize("আমার কোর্স",Normalizer.Form.NFC)
        return text(head)==courseHeading && text(heading)==courseHeading &&
            text(notice).removeSuffix("।")==Normalizer.normalize("আপনি এখনো কোনো কোর্সে এনরোল করেননি",Normalizer.Form.NFC)
    }
}
