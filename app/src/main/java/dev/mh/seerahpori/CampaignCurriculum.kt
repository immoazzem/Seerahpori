package dev.mh.seerahpori

import org.jsoup.nodes.Element

/** In the campaign rows, "free" is a label, not a link. Never synthesize a lesson URL. */
internal object CampaignCurriculum {
    private fun Element.direct(selector:String):Element? =
        children().singleOrNull { it.`is`(selector) }?.takeIf(PublicCourseDetails::activeControl)

    private fun plain(element:Element?,limit:Int):String {
        if(element==null || !PublicCourseDetails.activeControl(element)) return ""
        val clean=element.clone()
        clean.getAllElements().filter { it!==clean && !PublicCourseDetails.activeControl(it) }.forEach { it.remove() }
        clean.select("a,button,input,select,textarea,script,style,svg,iframe,template,noscript,form").remove()
        return clean.text().trim().takeIf { it.length in 1..limit }.orEmpty()
    }

    fun read(main:Element):List<PublicModule> {
        val section=main.select("section.course-block.curriculum-card[aria-labelledby=lp-curriculum]").singleOrNull()
            ?.takeIf(PublicCourseDetails::activeControl) ?: return emptyList()
        if(plain(section.direct("h2.course-block__title#lp-curriculum"),160).isEmpty()) return emptyList()
        val body=section.direct("div.curriculum") ?: return emptyList()
        val modules=body.children().filter { it.`is`("details.curriculum__module") && PublicCourseDetails.activeControl(it) }
        if(modules.size !in 1..120) return emptyList()
        val result=modules.mapNotNull { module ->
            val header=module.direct("summary.curriculum__head")?.direct(".curriculum__info") ?: return@mapNotNull null
            val title=plain(header.direct(".curriculum__title"),240).ifBlank { return@mapNotNull null }
            val list=module.direct("ol.curriculum__lessons") ?: return@mapNotNull null
            val rows=list.children().filter { it.`is`("li.curriculum__lesson") && PublicCourseDetails.activeControl(it) }
            if(rows.size !in 1..200) return@mapNotNull null
            val lessons=rows.mapNotNull lesson@{ row ->
                val identity=row.direct(".curriculum__lesson-body") ?: return@lesson null
                val number=plain(identity.direct(".curriculum__lesson-no"),80).ifBlank { return@lesson null }
                val name=plain(identity.direct(".curriculum__lesson-title"),240).ifBlank { return@lesson null }
                PublicLesson(name,number,row.hasClass("is-free"),null)
            }
            if(lessons.isEmpty()) null else PublicModule(title,plain(header.direct(".curriculum__meta"),120),lessons)
        }
        return result.takeIf { it.sumOf { m->m.lessons.size }<=1500 }.orEmpty()
    }

    private data class Record(val module:String,val row:PublicLesson)
    private fun records(modules:List<PublicModule>)=modules.flatMap { m->m.lessons.map { Record(m.title,it) } }

    /** Keep readable publisher rows even when a second source cannot confirm access.
     * Require the same module, unique number and visible lesson title. Links must be unique
     * and belong to the supported ordinary course identified by the campaign's explicit hero.
     */
    fun merge(modules:List<PublicModule>,hero:String?,detail:PublicCourseDetail?):List<PublicModule> {
        val reading=modules.map { m->m.copy(lessons=m.lessons.map { it.copy(preview=null) }) }
        val course=hero?.let(Student::preview)?.takeIf { it.slug=="quran-shikhi" } ?: return reading
        if(detail==null || detail.bundle || detail.url!=course.url) return reading
        val origin=records(reading).groupingBy { it.row.number }.eachCount()
        val rows=records(detail.modules)
        val numbers=rows.groupBy { it.row.number }
        val targets=rows.mapNotNull { it.row.preview }.groupingBy { it }.eachCount()
        val matched=reading.map { m->m.copy(lessons=m.lessons.map { row->
            val other=numbers[row.number]?.singleOrNull()
            val target=other?.row?.preview?.takeIf { url -> row.free && row.number.isNotBlank() && row.title.isNotBlank() &&
                origin[row.number]==1 && other.module==m.title && other.row.title==row.title && other.row.free &&
                targets[url]==1 && Student.preview(url)==course
            }
            row.copy(preview=target)
        }) }
        return matched.takeIf { records(it).count { entry->entry.row.preview==hero }==1 } ?: reading
    }
}
