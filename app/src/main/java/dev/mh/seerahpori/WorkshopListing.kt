package dev.mh.seerahpori

import org.jsoup.nodes.Element

/** This is an explicit-empty reader, not a parser for future workshop cards.
 * Unknown or conflicting evidence is never equivalent to an empty schedule. */
internal object WorkshopListing {
    fun emptyNotice(main:Element,hero:Element):List<String>? {
        val sections=main.children()
        if(sections.size!=2 || sections[0]!=hero) return null
        val listing=sections[1]
        if(listing.tagName()!="section" || !listing.hasClass("courses")) return null
        val empty=listing.children().singleOrNull() ?: return null
        if(empty.tagName()!="div" || empty.classNames()!=setOf("courses-empty")) return null
        if(listing.ownText().isNotBlank() || empty.ownText().isNotBlank()) return null
        val labels=empty.children()
        if(labels.size!=2) return null
        val expected=listOf("courses-empty__title","courses-empty__hint")
        val entries=labels.mapIndexed { index,e ->
            if(e.tagName()!="p" || e.classNames()!=setOf(expected[index]) || e.children().isNotEmpty()) return null
            if((listOf(e)+e.parents()).any { n ->
                n.hasAttr("hidden") || n.hasAttr("inert") || n.attr("aria-hidden").equals("true",true) ||
                    n.hasAttr("style") || n.classNames().any { it in setOf("hidden","sr-only","visually-hidden","d-none") }
            }) return null
            e.text().trim().takeIf { it.length in 1..1000 } ?: return null
        }
        return entries
    }
}
