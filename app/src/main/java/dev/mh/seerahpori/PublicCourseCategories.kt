package dev.mh.seerahpori

import org.jsoup.nodes.Document

/** Only category destinations advertised by the public catalog can become native filter chips. */
data class PublicCourseFilter(val url:String,val title:String,val count:Int)
data class PublicCourseIndex(val items:List<PublicCourse>,val filters:List<PublicCourseFilter>)

object PublicCourseCategories {
    private val path=Regex("""/courses(?:\?category=category-[0-9a-f]{6})?""")
    fun route(raw:String?):String? {
        if(raw==null) return null
        val relative=raw.removePrefix(Site.ROOT)
        return if(path.matches(relative)) Site.ROOT+relative else null
    }

    private fun count(text:String):Int {
        check(text.matches(Regex("[0-9০-৯]{1,6}"))) { "Unrecognized category count" }
        return text.map { if(it in '০'..'৯') '0'+(it-'০') else it }.joinToString("").toInt()
    }

    private fun menu(doc:Document,expected:String):List<PublicCourseFilter> {
        val region=doc.select("main section.courses nav.course-filters").singleOrNull()
            ?: error("Public category navigation missing")
        val links=region.select("a.course-filter")
        val active=mutableListOf<String>()
        val seen=mutableSetOf<String>()
        val options=links.map { el ->
            val url=route(el.attr("href")) ?: error("Unrecognized catalog destination")
            check(seen.add(url)) { "Duplicate catalog destination" }
            val current=el.attr("aria-current")=="page"
            check(current==el.hasClass("is-active")) { "Inconsistent category selection" }
            if(current) active.add(url)
            val name=el.ownText().trim()
            check(name.isNotEmpty() && name.length<=100) { "Category label missing" }
            val value=el.select(".course-filter__count").singleOrNull() ?: error("Category count missing")
            PublicCourseFilter(url,name,count(value.text().trim()))
        }
        check(Site.CATALOG in seen && active.singleOrNull()==expected) { "The catalog did not select the requested category" }
        return options
    }

    internal fun confirmedEmpty(doc:Document,expected:String):Boolean {
        val url=route(expected) ?: return false
        if(doc.select("main section.courses article.course-card").isNotEmpty()) return false
        return menu(doc,url).single { it.url==url }.count==0
    }

    fun parse(expected:String,doc:Document):PublicCourseIndex {
        require(route(expected)==expected)
        val filters=menu(doc,expected)
        val items=PublicCourses.list(doc,expected)
        val entries=doc.select("main section.courses article.course-card")
        check(items.size==entries.size) { "A listed course could not be read" }
        // The site's All count omits the separate bundle rail. A category response is authoritative:
        // never derive membership from labels on the All page (a card can have no category badge).
        check(items.count { !it.bundle }==filters.single { it.url==expected }.count) { "Course count did not reconcile" }
        return PublicCourseIndex(items,filters)
    }

    fun load(url:String):PublicCourseIndex=parse(url,PublicCourses.fetch(url))
}
