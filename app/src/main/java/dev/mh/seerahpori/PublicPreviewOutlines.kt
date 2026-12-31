package dev.mh.seerahpori

import org.jsoup.nodes.Document

/** This screen joins two anonymous publisher pages. An outline title is never an access grant. */
internal object PublicPreviewOutlines {
    private const val detailsLabel="কোর্সের বিস্তারিত দেখুন"
    fun source(current:String,doc:Document):String? {
        val parent=Student.preview(current)?.url ?: return null
        if(doc.location()!=current) return null
        val main=doc.select("main").singleOrNull() ?: return null
        val link=main.select("a[href]").singleOrNull { it.text()==detailsLabel } ?: return null
        if(!PublicCourseDetails.activeControl(link) || link.hasAttr("download") || link.hasAttr("onclick")) return null
        val plain=link.clone()
        plain.getAllElements().filter { it!==plain && !PublicCourseDetails.activeControl(it) }.forEach { it.remove() }
        plain.select("svg,script,style,template,noscript,form").remove()
        if(plain.text()!=detailsLabel) return null
        val raw=link.attr("href")
        return parent.takeIf { (raw==parent || raw==parent.removePrefix(Site.ROOT)) && link.absUrl("href")==parent }
    }

    fun checked(current:String,source:String,detail:PublicCourseDetail):PreviewCourseOutline? {
        if(Student.preview(current)?.url!=source || detail.url!=source || detail.bundle) return null
        val counts=detail.modules.flatMap{it.lessons}.mapNotNull { row->
            row.preview?.takeIf{row.free && Student.preview(it)?.url==source}
        }.groupingBy{it}.eachCount()
        if(counts[current]!=1) return null
        return PreviewCourseOutline(detail.title,detail.modules,current,counts.filterValues{it==1}.keys)
    }
}

internal class PreviewCourseOutline(val courseTitle:String,val modules:List<PublicModule>,
    private val current:String,private val available:Set<String>) {
    val total=modules.sumOf{it.lessons.size}
    fun canOpen(link:String)=link!=current && link in available
    fun search(raw:String):List<PublicModule> = modules.searchPublicLessons(raw)
}

private val classNumber=Regex("""[0-9]+(?:\.[0-9]+)?""")

/** An exact numerical query is a whole class number, in either digit script. */
internal fun List<PublicModule>.searchPublicLessons(raw:String):List<PublicModule> {
    val query=raw.western().trim()
    if(query.isEmpty()) return this
    val exact=classNumber.matches(query)
    return mapNotNull { module ->
        if(!exact && module.title.western().contains(query,true)) module else {
            val rows=module.lessons.filter {
                if(exact) classNumber.findAll(it.number.western()).any{num->num.value==query}
                else it.title.western().contains(query,true) || it.number.western().contains(query,true)
            }
            if(rows.isEmpty()) null else module.copy(lessons=rows)
        }
    }
}

/** Filter already-published rows only. Keep original module identities for disclosure state;
 * "free" denotes the site's label, not a supported player target or account entitlement. */
internal fun findPublicOutline(modules:List<PublicModule>,query:String,freeOnly:Boolean,markedOnly:Boolean):
    List<Pair<Int,PublicModule>> = modules.mapIndexedNotNull { index,original ->
    val rows=original.lessons.filter { (!freeOnly || it.free) && (!markedOnly || it.advertisesHomework) }
    if(rows.isEmpty()) null else listOf(if(rows.size==original.lessons.size) original else original.copy(lessons=rows))
        .searchPublicLessons(query).singleOrNull()?.let { index to it }
}
