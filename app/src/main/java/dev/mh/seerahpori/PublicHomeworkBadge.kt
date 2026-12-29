package dev.mh.seerahpori

import org.jsoup.nodes.Element

/** Positive, row-local public metadata only; a badge is never an assignment, result or access grant. */
internal object PublicHomeworkBadge {
    private val hidden=setOf("hidden","is-hidden","d-none","invisible","sr-only","visually-hidden","screen-reader-only")
    private val transparent=Regex("""(?:^|;)opacity:(?:0(?:[.]0+)?|[.]0+)%?(?:!important)?(?:;|$)""")
    fun present(row:Element):Boolean {
        val list=row.parent() ?: return false
        if(list.normalName()!="ol" || !list.hasClass("curriculum__lessons") ||
            list.parent()?.let { it.normalName()=="details" && it.hasClass("curriculum__module") }!=true) return false
        val body=row.children().singleOrNull { it.normalName()=="span" && it.hasClass("curriculum__lesson-body") } ?: return false
        val title=row.select(".curriculum__lesson-title").singleOrNull() ?: return false
        if(title.parent()!==body || title.normalName()!="span" || !PublicCourseDetails.activeControl(title)) return false
        val tag=row.select(".curriculum__tag").singleOrNull() ?: return false
        if(tag.parent()!==body || tag.normalName()!="span" || tag.ownText()!="হোমওয়ার্ক" ||
            !PublicCourseDetails.activeControl(tag)) return false
        if((sequenceOf(tag)+tag.parents().asSequence()).any { n ->
            val style=n.attr("style").lowercase().replace(Regex("\\s+"),"")
            n.normalName() in setOf("a","button","dialog") || n.hasAttr("role") && n.attr("role") in setOf("button","link") ||
                n.attributes().any { it.key.startsWith("on",true) } || n.classNames().any { it.lowercase() in hidden } ||
                n.attr("aria-hidden").trim().equals("true",true) || "content-visibility:hidden" in style ||
                "visibility:collapse" in style || transparent.containsMatchIn(style)
        }) return false
        // The publisher uses a decorative pencil SVG followed by plain text; do not read labels from markup.
        val icons=tag.children()
        return icons.isEmpty() || (icons.size==1 && icons[0].normalName()=="svg" &&
            icons[0].attr("aria-hidden")=="true" && icons[0].text().isEmpty() &&
            icons[0].getAllElements().drop(1).all { it.normalName()=="path" })
    }
}

internal fun PublicModule.withHomeworkFilter(onlyMarked:Boolean):PublicModule? {
    if(!onlyMarked) return this
    val marked=lessons.filter { it.advertisesHomework }
    return if(marked.isEmpty()) null else copy(lessons=marked)
}
