package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** A first-party footer links a general policy, not a transaction or this learner's eligibility. */
internal object CourseRefundSource {
    private const val label="রিফান্ড পলিসি"
    private val hidden=setOf("hidden","is-hidden","d-none","invisible","sr-only","visually-hidden","screen-reader-only")
    private val transparent=Regex("""(?:^|;)opacity:(?:0(?:\.0+)?|\.0+)%?(?:!important)?(?:;|$)""")
    private fun ordinary(u:String)=u.startsWith(Site.CATALOG+"/") && PublicCourseRoutes.detail(u)==u
    private fun visible(e:Element)=PublicCourseDetails.activeControl(e) &&
        (sequenceOf(e)+e.parents().asSequence()).none { n ->
            val css=n.attr("style").lowercase().replace(Regex("\\s+"),"")
            n.classNames().any {it.lowercase() in hidden} || "visibility:collapse" in css ||
                "content-visibility:hidden" in css || transparent.containsMatchIn(css) ||
                n.attributes().any {it.key.startsWith("on",ignoreCase=true)} ||
                n.normalName() in setOf("button","details","dialog","iframe","script","style")
        }
    fun link(source:String,doc:Document):PolicyTab? {
        if(!ordinary(source) || doc.location()!=source || doc.select("base[href]").isNotEmpty()) return null
        val canonical=doc.head().select("link[rel]").singleOrNull { n ->
            n.attr("rel").split(Regex("\\s+")).any {it.equals("canonical",true)}
        } ?: return null
        if(canonical.attr("href") !in setOf(source,source.removePrefix(Site.ROOT)) || canonical.absUrl("href")!=source) return null
        val footer=doc.select("footer").singleOrNull() ?: return null
        if(footer.closest("main,article")!=null) return null
        val heading=footer.select("h4").singleOrNull {it.ownText()=="নীতিমালা"} ?: return null
        if(!visible(heading) || heading.children().isNotEmpty()) return null
        val group=heading.parent() ?: return null
        if(group===footer || group.normalName() !in setOf("div","nav","section") ||
            group.select("h1,h2,h3,h4,h5,h6").size!=1) return null
        // Footer-bottom may independently repeat this link. It cannot supply a missing
        // policy-column action, nor is it a second competing link in this column.
        val a=group.select("a").singleOrNull { it.ownText()==label ||
            it.attr("href") in setOf("/refund",Site.REFUND) } ?: return null
        if(a.attr("href") !in setOf("/refund",Site.REFUND) || a.absUrl("href")!=Site.REFUND ||
            a.ownText()!=label || a.children().isNotEmpty() || !visible(a) || a.hasAttr("download") ||
            a.hasAttr("ping") || a.hasAttr("role") || a.hasAttr("tabindex") ||
            a.hasAttr("target") && a.attr("target")!="_self") return null
        return PolicyTab(Site.REFUND,label)
    }

    /** Recheck the anonymous catalog before this original, ordinary course. A recalled
     * label never authorizes an arbitrary GET; both the destination and transport are fixed. */
    fun current(source:String,expectedLabel:String,catalog:(String)->PublicCourseIndex,
        detail:(String)->PublicCourseDetail):PolicyTab? {
        if(!ordinary(source) || expectedLabel!=label ||
            catalog(Site.CATALOG).items.singleOrNull {it.url==source}?.bundle!=false) return null
        return detail(source).takeIf {it.url==source && !it.bundle}?.refundPolicy
            ?.takeIf {it==PolicyTab(Site.REFUND,expectedLabel)}
    }
}
