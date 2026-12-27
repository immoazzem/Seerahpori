package dev.mh.seerahpori

/** A public shelf-to-course navigation identity, not a gift quote or entitlement. */
data class GiftCourseLink(val url:String,val title:String) {
    internal fun read(gifts:()->DiscoveryInfo,catalog:()->PublicCourseIndex,detail:(String)->PublicCourseDetail):GiftCourseRead? {
        if(PublicCourseRoutes.detail(url)!=url || !url.startsWith(Site.CATALOG+"/") || title.isBlank() || title.length>250) return null
        val shelf=gifts()
        if(shelf.route!=Site.GIFT) return null
        val offered=shelf.cards.singleOrNull { it.giftCourse?.url==url } ?: return null
        if(offered.giftCourse!=this || offered.title!=title) return null
        val index=catalog()
        val listed=index.items.singleOrNull { it.url==url } ?: return null
        if(listed.bundle || listed.title!=title) return null
        val course=detail(url)
        return if(!course.bundle && course.url==url && course.title==title) GiftCourseRead(index,course) else null
    }
}

internal data class GiftCourseRead(val catalog:PublicCourseIndex,val course:PublicCourseDetail)
