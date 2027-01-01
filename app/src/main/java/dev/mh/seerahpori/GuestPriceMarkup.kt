package dev.mh.seerahpori

import org.jsoup.nodes.Element

internal object GuestPriceMarkup {
    internal fun visible(e:Element)=(sequenceOf(e)+e.parents().asSequence()).none { n ->
        val style=n.attr("style").lowercase().replace(Regex("\\s+"),"")
        n.normalName() in setOf("template","script","noscript","style") || n.hasAttr("hidden") || n.hasAttr("disabled") ||
            n.hasAttr("inert") || n.attr("aria-hidden").equals("true",true) || n.attr("aria-disabled").equals("true",true) ||
            "display:none" in style || "visibility:hidden" in style
    }
    internal fun child(e:Element,css:String)=e.children().filter { it.`is`(css) }.singleOrNull()?.takeIf(::visible)
    internal fun plain(e:Element?)=e?.takeIf { it.childrenSize()==0 && visible(it) }?.ownText()?.trim()
    internal fun anchor(e:Element,expected:String)=e.hasAttr("href") && !e.hasAttr("onclick") && !e.hasAttr("download") &&
        e.attr("href") in setOf(expected,expected.removePrefix(Site.ROOT))
}
