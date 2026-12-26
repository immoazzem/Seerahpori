package dev.mh.seerahpori

import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode

/** Only visible identity crosses requests; React can issue a new aria-controls ID each render. */
internal data class CampaignInstructorKey(val name:String,val role:String,val teasers:List<String>)

internal object CampaignInstructorPanel {
    // These are the two labels observed by opening AND closing this public campaign control.
    const val MORE="আরও পড়ুন"
    const val LESS="কম দেখুন"
    private val references=Regex("\\s+")
    private val idFormat=Regex("[A-Za-z_][A-Za-z0-9_.:-]{0,95}")

    private fun Element.only(vararg names:String)=attributes().all { it.key in names }
    private fun Element.soleChild():Element? {
        if(childNodes().any { it !is Element && !(it is TextNode && it.isBlank) }) return null
        return children().singleOrNull()
    }

    /** Inspect only the exact button/panel wiring. Do not read the panel text at discovery time. */
    fun resolve(body:Element):Element? {
        val button=body.children().singleOrNull {it.tagName()=="button" && it.hasClass("lp-more")} ?: return null
        if(!button.only("type","class","aria-expanded","aria-controls") || button.classNames()!=setOf("lp-more") ||
            button.attr("type")!="button" || button.attr("aria-expanded")!="false" || button.ownText()!=MORE) return null
        if(button.childrenSize()>1 || button.children().any {it.tagName()!="svg" || it.attr("aria-hidden")!="true" ||
                it.getAllElements().any { n->n.tagName() !in setOf("svg","path","polyline","line") ||
                    n.attributes().any { a->a.key.startsWith("on",true) || a.key.lowercase() in setOf("href","xlink:href","tabindex","role","style","aria-controls") }
                } } ||
            button.childNodes().any { it !is TextNode && it !is Element }) return null
        val id=button.attr("aria-controls")
        if(!idFormat.matches(id)) return null
        val panel=button.previousElementSibling()?.takeIf {
            it.tagName()=="div" && it.id()==id && it.hasAttr("hidden") && it.attr("hidden") in setOf("","hidden") && it.only("id","hidden")
        } ?: return null
        val before=panel.previousElementSibling() ?: return null
        if(before.tagName()!="p" || before.classNames()!=setOf("lp-teacher__bio") ||
            !before.only("class") || !PublicCourseDetails.activeControl(before)) return null
        val owner=body.ownerDocument() ?: return null
        if(owner.getElementsByAttributeValue("id",id).singleOrNull()!==panel ||
            owner.getElementsByAttribute("aria-controls").singleOrNull { id in it.attr("aria-controls").split(references) }!==button) return null
        val p=panel.soleChild() ?: return null
        // The observed public target is exactly one ordinary text node. Never remove a
        // descendant's hidden flags, flatten links or merge other siblings to fill a biography.
        if(p.tagName()!="p" || p.classNames()!=setOf("lp-teacher__bio") || !p.only("class") ||
            p.childNodes().singleOrNull() !is TextNode) return null
        return p
    }

    /** Called only for the explicitly selected card after rechecking its current source. */
    fun paragraphs(p:Element):List<String>? {
        val raw=(p.childNodes().singleOrNull() as? TextNode)?.wholeText?.replace("\r\n","\n")?.trim() ?: return null
        if(raw.length !in 1..8000 || raw.any { it.isISOControl() && it!='\n' && it!='\t' }) return null
        return raw.split(Regex("\\n[\\t ]*\\n+")).map(String::trim)
            .takeIf { it.size in 1..16 && it.all { part->part.length in 1..4000 } }
    }
}
