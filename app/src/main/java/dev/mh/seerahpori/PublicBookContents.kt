package dev.mh.seerahpori

import org.jsoup.nodes.Element
import java.text.Normalizer

/** Published chapter names on a *public listing*. No reader URLs, links or chapter bodies. */
data class BookContentsDisclosure(val label:String,val rows:List<String>,val initiallyOpen:Boolean)

private val suppressedTags=setOf("a","button","input","textarea","select","form","script","style","template",
    "noscript","svg","iframe","audio","video")
private val hiddenStyle=Regex("""(?:^|;)\s*(?:display\s*:\s*none|visibility\s*:\s*(?:hidden|collapse))\s*(?:!\s*important\s*)?(?:;|$)""",RegexOption.IGNORE_CASE)
private fun Element.suppressed()=normalName() in suppressedTags || hasAttr("hidden") || hasAttr("inert") ||
    hasAttr("disabled") || hasAttr("onclick") || attr("aria-hidden").equals("true",true) ||
    attr("aria-disabled").equals("true",true) || hiddenStyle.containsMatchIn(attr("style"))
private fun Element.published()=!suppressed() && parents().none { it.suppressed() }
private val nestedPanels=setOf("details","summary","dialog")
private fun Element.caption():String {
    if(!published()) return ""
    val clean=clone()
    // A nested disclosure is a separate control, not part of this printed title. The
    // actual table-level <details> remains eligible as the explicitly checked parent.
    clean.getAllElements().toList().drop(1).filter {
        it.suppressed() || it.normalName() in nestedPanels
    }.forEach {it.remove()}
    return clean.text().trim()
}
private fun digits(text:String):Int? {
    val raw=text.trim()
    if(raw.isEmpty() || raw.length>7 || raw.any {it !in '০'..'৯' && it !in '0'..'9'}) return null
    return raw.map { if(it in '০'..'৯') '0'+(it-'০') else it }.joinToString("").toIntOrNull()
}
private fun nfc(text:String)=Normalizer.normalize(text,Normalizer.Form.NFC)
private val moreLabel=Regex("""আরও\s+([০-৯0-9]+)\s*টি\s+"""+Regex.escape(nfc("অধ্যায়"))+"""\s+দেখুন""")

private fun chapterRows(list:Element,start:Int):List<String>? {
    if(!list.published() || list.normalName()!="ol" || !list.hasClass("book-toc") || list.hasAttr("reversed")) return null
    if(if(list.hasAttr("start")) digits(list.attr("start"))!=start else start!=1) return null
    val rows=mutableListOf<String>()
    for((i,row) in list.children().withIndex()) {
        if(row.normalName()!="li" || !row.published() || row.hasAttr("value")) return null
        val pair=row.children()
        if(pair.size!=2 || !pair[0].`is`("span.book-toc__num") || !pair[1].`is`("span.book-toc__name")) return null
        if(digits(pair[0].caption())!=start+i) return null
        val name=pair[1].caption()
        if(name.isBlank()) return null
        rows+=name
    }
    return rows.takeIf {it.isNotEmpty()}
}

internal fun publicBookContents(layout:Element):Pair<List<String>,BookContentsDisclosure?> {
    val empty=emptyList<String>() to null
    val body=layout.children().singleOrNull {it.hasClass("book-layout__body")} ?: return empty
    val section=body.children().singleOrNull {it.`is`("section.book-section[aria-labelledby=contents-heading]")} ?: return empty
    val heading=section.children().singleOrNull {it.`is`("h2.book-section__title#contents-heading")} ?: return empty
    if(!heading.published() || heading.ownText().isBlank()) return empty
    val primary=section.children().singleOrNull {it.normalName()=="ol"}?.let {chapterRows(it,1)} ?: return empty
    val firstOnly=primary to null
    val detail=section.children().singleOrNull {it.normalName()=="details"} ?: return firstOnly
    if(!detail.hasClass("book-toc__more") || !detail.published()) return firstOnly
    val parts=detail.children()
    if(parts.size!=2 || parts[0].normalName()!="summary" || parts[0].children().isNotEmpty()) return firstOnly
    val label=parts[0].caption()
    val announced=moreLabel.matchEntire(nfc(label))?.groupValues?.get(1)?.let(::digits) ?: return firstOnly
    val extra=chapterRows(parts[1],primary.size+1) ?: return firstOnly
    val total=heading.children().singleOrNull {it.`is`("span.book-section__count")}?.caption()?.let(::digits)
    if(announced!=extra.size || total!=primary.size+extra.size) return firstOnly
    return primary to BookContentsDisclosure(label,extra,detail.hasAttr("open"))
}
