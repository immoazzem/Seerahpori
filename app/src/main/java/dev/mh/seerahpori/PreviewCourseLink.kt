package dev.mh.seerahpori

import org.jsoup.nodes.Document

/** An existing first-party guest class must link to this ordinary course, and the live course
 * must still list that precise free class. Neither piece alone is evidence of entitlement. */
internal data class PreviewCourseLink(val current:String,val parent:String) {
    fun read(preview:(String)->Document,catalog:()->PublicCourseIndex,
        detail:(String)->PublicCourseDetail):PublicCourseDetail? {
        if(Student.preview(current)?.url!=parent || PublicCourseRoutes.detail(parent)!=parent) return null
        if(PublicPreviewOutlines.source(current,preview(current))!=parent) return null
        val listed=catalog().items.singleOrNull { it.url==parent } ?: return null
        if(listed.bundle || listed.title.isBlank()) return null
        val info=detail(parent)
        return info.takeIf { it.title==listed.title && PublicPreviewOutlines.checked(current,parent,it)!=null }
    }
}
