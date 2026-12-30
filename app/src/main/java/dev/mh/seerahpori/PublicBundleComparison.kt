package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** A comparison the publisher actually labels, not a sum of item prices or a checkout quote.
 * Keep display strings unchanged; arithmetic is a rejection check, never a source of figures. */
@ConsistentCopyVisibility
data class PublicBundleComparison private constructor(val url:String,val title:String,val separately:String,
    val bundlePrice:String,val saving:String,val percent:String) {

    internal fun agrees(listed:PublicCourse?):Boolean = listed!=null && listed.bundle && listed.url==url &&
        listed.title==title && listed.price==bundlePrice && listed.original==separately

    companion object {
        private val price=Regex("""৳(?:[1-9][0-9]{0,8}|[1-9][0-9]{0,2}(?:,[0-9]{3}){1,2}|[১-৯][০-৯]{0,8}|[১-৯][০-৯]{0,2}(?:,[০-৯]{3}){1,2})""")
        private val percentage=Regex("""([1-9][0-9]?|100|[১-৯][০-৯]?|১০০)% কম""")
        private val hiddenClasses=setOf("hidden","is-hidden","d-none","sr-only","invisible","visually-hidden")
        private val excluded=setOf("a","button","form","template","noscript","script","style","dialog","details","iframe")
        private fun visible(e:Element):Boolean=(sequenceOf(e)+e.parents().asSequence()).none { n ->
            n.normalName() in excluded || listOf("hidden","inert","disabled","onclick","popover","contenteditable").any(n::hasAttr) ||
                n.attr("aria-hidden").trim().equals("true",true) || n.attr("aria-disabled").trim().equals("true",true) ||
                n.attr("role").lowercase() in setOf("link","button") || n.classNames().any { it.lowercase() in hiddenClasses } ||
                n.attr("style").isNotBlank() // No inline styling on the confirmed reader path: unknown presentation is not evidence.
        }
        private fun Element.child(css:String):Element?=children().singleOrNull { it.`is`(css) }
        private fun plain(e:Element?):String?=e?.takeIf { visible(it) && it.childrenSize()==0 }?.ownText()?.takeIf(String::isNotBlank)
        private fun digits(s:String)=s.filter { it!=',' && it!='৳' }.map {
            if(it in '০'..'৯') '0'+(it-'০') else it
        }.joinToString("").toLong()

        internal fun read(url:String,doc:Document,expectedTitle:String):PublicBundleComparison? {
            if(PublicCourseRoutes.detail(url)!=url || !url.startsWith(Site.ROOT+"/bundles/") || doc.location()!=url) return null
            val canonical=doc.select("link[rel]").filter { it.attr("rel").split(Regex("""\s+""")).any { t->t.equals("canonical",true) } }
                .singleOrNull() ?: return null
            if(canonical.parent()!==doc.head() || canonical.attr("href") !in setOf(url,url.removePrefix(Site.ROOT))) return null
            val main=doc.select("main").singleOrNull() ?: return null
            val layout=main.child("div.course-layout") ?: return null
            val body=layout.child("div.course-main") ?: return null
            val h1=body.child("header.course-head")?.child("h1.course-head__title") ?: return null
            if(main.select("h1").singleOrNull()!==h1 || plain(h1)!=expectedTitle || expectedTitle.isBlank()) return null
            val section=body.child("section.course-block[aria-labelledby=includes-heading]") ?: return null
            val heading=section.child("h2.course-block__title#includes-heading") ?: return null
            if(doc.select("[id=includes-heading]").singleOrNull()!==heading || plain(heading)!="এই বান্ডেলে যা যা আছে") return null
            val sum=section.child("div.bundle-sum") ?: return null
            if(main.select(".bundle-sum").singleOrNull()!==sum || sum.childrenSize()!=3 || sum.ownText().isNotEmpty() ||
                plain(sum.child("p.bundle-sum__title"))!="হিসাবটা দেখুন") return null
            val rows=sum.child("dl.bundle-sum__rows") ?: return null
            if(rows.childrenSize()!=2 || rows.ownText().isNotEmpty()) return null
            val before=rows.child("div:not(.bundle-sum__now)") ?: return null
            val now=rows.child("div.bundle-sum__now") ?: return null
            if(listOf(before,now).any { it.childrenSize()!=2 || it.ownText().isNotEmpty() } ||
                plain(before.child("dt"))!="আলাদা আলাদা কিনলে" || plain(now.child("dt"))!="বান্ডেলে নিলে") return null
            val oldField=before.child("dd") ?: return null
            if(oldField.childrenSize()!=1 || oldField.ownText().isNotEmpty()) return null
            val separate=plain(oldField.child("del")) ?: return null
            val current=plain(now.child("dd")) ?: return null
            val saved=sum.child("p.bundle-sum__saved") ?: return null
            if(saved.childrenSize()!=1 || !saved.ownText().startsWith("আপনার সাশ্রয় ")) return null
            val amount=saved.ownText().removePrefix("আপনার সাশ্রয় ")
            val pct=percentage.matchEntire(plain(saved.child("span.bundle-sum__percent")).orEmpty())?.groupValues?.get(1) ?: return null
            if(!listOf(separate,current,amount).all(price::matches)) return null
            val total=digits(separate); val difference=digits(amount)
            if(total-digits(current)!=difference || (100*difference+total/2)/total!=digits(pct)) return null

            // Reject disagreement with the distinct, same-document price card; never reconstruct a missing panel from it.
            val card=layout.child("aside.course-aside")?.child("div.price-card") ?: return null
            if(main.select(".price-card").singleOrNull()!==card || plain(card.child("p.price-card__label"))!="বান্ডেলের মূল্য") return null
            val fees=card.child("p.price-card__price") ?: return null
            if(fees.childrenSize()!=2 || fees.ownText().isNotEmpty() ||
                plain(fees.child("span.price-card__final"))!=current || plain(fees.child("del.price-card__original"))!=separate ||
                plain(card.child("p.price-card__save"))!="আপনি বাঁচাচ্ছেন $amount ($pct% ছাড়)") return null
            return PublicBundleComparison(url,expectedTitle,separate,current,amount,pct)
        }
    }
}
