package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** A read-only quotation from one public course's fee card. Never read a checkout URL, coupon
 * input, FAQ or footer to infer how the learner can pay. New or ambiguous wording needs review. */
internal object PublicCoursePaymentNotice {
    private const val method="(?:বিকাশ|নগদ|রকেট|কার্ড)"
    private val paymentLine=Regex("$method(?:(?:,\\s*| (?:বা|অথবা|ও) )$method){0,3} দিয়ে (?:নিরাপদে )?পেমেন্ট করুন[।.]")
    private val hiddenClasses=setOf("hidden","is-hidden","d-none","visually-hidden","sr-only","invisible")
    private val transparent=Regex("""(?:^|;)opacity:(?:0(?:[.]0+)?|[.]0+)%?(?:!important)?(?:;|$)""")
    private fun visiblePlainField(node:Element,visible:(Element)->Boolean):Boolean {
        if(!visible(node)) return false
        return (sequenceOf(node)+node.parents().asSequence()).none { element ->
            val style=element.attr("style").lowercase().replace(Regex("\\s+"),"")
            element.classNames().any { it.lowercase() in hiddenClasses } ||
                "content-visibility:hidden" in style || "visibility:collapse" in style || transparent.containsMatchIn(style) ||
                element.normalName() in setOf("a","button","details","dialog") ||
                element.attr("role").lowercase() in setOf("link","button") ||
                (element===node && (element.hasAttr("tabindex") || element.attributes().asList().any { it.key.startsWith("on",ignoreCase=true) }))
        }
    }

    fun read(course:String,doc:Document,priceCard:Element?,visible:(Element)->Boolean):String? {
        if(!course.startsWith(Site.CATALOG+"/") || PublicCourseRoutes.detail(course)!=course || priceCard==null) return null
        val canonical=doc.select("link[rel]").filter {
            it.attr("rel").split(Regex("\\s+")).any{token->token.equals("canonical",true)}
        }
        if(canonical.size>1 || canonical.any{it.absUrl("href")!=course} ||
            doc.location().let { it.isNotEmpty() && it!=course } || (doc.location()!=course && canonical.isEmpty())) return null
        val main=doc.select("main").singleOrNull() ?: return null
        val layout=main.children().singleOrNull { it.hasClass("course-layout") && it.hasClass("container") } ?: return null
        val aside=layout.children().singleOrNull { it.normalName()=="aside" && it.hasClass("course-aside") } ?: return null
        val card=aside.children().singleOrNull { it.hasClass("price-card") } ?: return null
        if(card!==priceCard) return null
        val fee=card.select(".price-card__final").singleOrNull() ?: return null
        if(!visiblePlainField(fee,visible) || fee.text().isBlank()) return null
        val enroll=card.children().singleOrNull { it.hasClass("enroll") } ?: return null
        val note=enroll.children().singleOrNull { it.hasClass("enroll__note") } ?: return null
        if(note.normalName()!="p" || note.children().isNotEmpty() || !visiblePlainField(note,visible)) return null
        return note.ownText().takeIf(paymentLine::matches)
    }
}
