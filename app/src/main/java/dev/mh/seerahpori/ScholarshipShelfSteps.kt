package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode

/** Read only the numbered guidance above the selected public scholarship shelf.
 * The site's decision on a particular applicant or sponsored place is not known here. */
internal object ScholarshipShelfSteps {
    private val hidden=Regex("""(?:^|;)\s*(?:display\s*:\s*none|visibility\s*:\s*(?:hidden|collapse)|content-visibility\s*:\s*hidden)\s*(?:!\s*important\s*)?(?:;|$)""",RegexOption.IGNORE_CASE)
    private fun Element.shown()=(sequenceOf(this)+parents().asSequence()).none {
        it.hasAttr("hidden") || it.hasAttr("inert") || it.hasAttr("disabled") || it.hasAttr("onclick") ||
            it.attr("aria-hidden").trim().equals("true",true) || it.attr("aria-disabled").trim().equals("true",true) ||
            it.normalName() in setOf("form","button","template","noscript") || hidden.containsMatchIn(it.attr("style"))
    }
    private fun Element.one(css:String)=select(css).singleOrNull()
    private fun Element.direct(css:String)=one(css)?.takeIf { it.parent()===this }
    private fun tabMatches(nav:Element,give:Boolean,selected:Boolean):Boolean {
        val target=if(give) "/scholarship" else "/scholarship?tab=apply"
        val label=if(give) "স্কলারশিপ দিন" else "স্কলারশিপ নিন"
        val tab=nav.children().singleOrNull { it.attr("href")==target } ?: return false
        return tab.normalName()=="a" && tab.hasClass("sch-tabs__tab") && tab.shown() && !tab.hasAttr("download") &&
            tab.ownText()==label && tab.text()==label && tab.hasClass("is-active")==selected &&
            (if(selected) tab.attr("aria-current")=="page" else !tab.hasAttr("aria-current"))
    }
    fun read(route:String,doc:Document):List<String> {
        val give=when(route) { Site.SCHOLARSHIP -> true; Site.SCHOLARSHIP_APPLY -> false; else -> return emptyList() }
        if(doc.location()!=route) return emptyList()
        val canonical=doc.select("link[rel]").filter { it.attr("rel").split(Regex("\\s+")).any { t -> t.equals("canonical",true) } }
        if(canonical.size>1 || canonical.any { it.parent()!==doc.head() || it.attr("href")!=route }) return emptyList()
        val main=doc.one("main") ?: return emptyList()
        val hero=main.direct("section.sch-hero") ?: return emptyList()
        val inner=hero.direct(".sch-hero__inner") ?: return emptyList()
        val tabs=inner.direct("nav.sch-tabs") ?: return emptyList()
        if(tabs.childrenSize()!=2 || !tabMatches(tabs,true,give) || !tabMatches(tabs,false,!give)) return emptyList()
        val products=doc.one("[id=products]") ?: return emptyList()
        if(products.parent()!==main || products.normalName()!="section" || !products.hasClass("sch-products") ||
            products.attr("aria-labelledby")!="sch-products-title") return emptyList()
        val head=products.direct("div.sch-products__head") ?: return emptyList()
        val title=doc.one("[id=sch-products-title]") ?: return emptyList()
        val expected=if(give) "যেটির স্কলারশিপ দিতে চান" else "যেটির জন্য আবেদন করবেন"
        if(title.parent()!==head || title.normalName()!="h2" || !title.hasClass("gift-section__title") ||
            title.childrenSize()!=0 || !title.shown() || title.ownText()!=expected) return emptyList()
        val list=products.one(".sch-steps") ?: return emptyList()
        if(list.parent()!==head || list.normalName()!="ol" || list.childrenSize() !in 1..12 ||
            list.hasAttr("reversed") || list.hasAttr("start") || !list.shown() ||
            list.childNodes().any { it !is Element && !(it is TextNode && it.isBlank) }) return emptyList()
        val seen=mutableSetOf<String>()
        return list.children().mapIndexed { i, row ->
            val parts=row.childNodes().filterNot { it is TextNode && it.isBlank }
            val number=parts.firstOrNull() as? Element ?: return emptyList()
            if(row.normalName()!="li" || row.hasAttr("value") || !row.shown() || parts.size<2 ||
                number.normalName()!="span" || !number.shown() || number.childNodes().any { it !is TextNode } ||
                parts.drop(1).any { it !is TextNode }) return emptyList()
            val marker=number.ownText()
            val index=(i+1).toString()
            val bn=index.map { '০'+(it-'0') }.joinToString("")
            val line=row.ownText()
            if(marker!=bn && marker!=index || line.length !in 1..400 || !seen.add(line)) return emptyList()
            "$marker. $line"
        }
    }
}
