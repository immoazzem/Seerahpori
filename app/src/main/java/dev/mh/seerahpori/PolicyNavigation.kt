package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

data class PolicyTab(val url:String,val label:String)
data class PolicyHeader(val tabs:List<PolicyTab> = emptyList(),val conflictingDocument:Boolean=false)
internal data class PolicyVisit(val tab:PolicyTab,val item:Int=0,val offset:Int=0)
internal data class PolicyReading(val document:PublicPolicy?)

/** Only the three first-party documents which already have independent Settings entries. */
internal object PolicyNavigation {
    val documents=listOf(Site.POLICY,Site.TERMS,Site.REFUND)
    const val maxVisits=64
    private val concealed=setOf("hidden","visually-hidden","sr-only","screen-reader-only","d-none","invisible")

    private fun route(node:Element):String? {
        val raw=node.attr("href")
        val url=documents.singleOrNull { raw==it || raw==it.removePrefix(Site.ROOT) } ?: return null
        return url.takeIf { node.absUrl("href")==it }
    }

    private fun visible(node:Element)=PublicCourseDetails.activeControl(node) &&
        (sequenceOf(node)+node.parents().asSequence()).none { ancestor ->
            ancestor.attr("style").isNotBlank() || ancestor.classNames().any { it.lowercase() in concealed } ||
                ancestor.attributes().any { it.key.startsWith("on",true) } ||
                ancestor.tagName() in setOf("button","dialog","script","style","iframe")
        }

    fun header(url:String,doc:Document,article:Element,title:String):PolicyHeader {
        val noHeader=PolicyHeader()
        val conflict=PolicyHeader(conflictingDocument=true)
        if(doc.location().isNotEmpty() && doc.location()!=url) return conflict
        val canonical=doc.head().select("link[rel]").filter { link ->
            link.attr("rel").split(Regex("\\s+")).any { it.equals("canonical",true) }
        }
        if(canonical.isEmpty()) return noHeader // direct reader may still show the legacy publisher text
        if(canonical.size!=1 || doc.select("base[href]").isNotEmpty() || route(canonical.single())!=url) return conflict
        if(doc.location()!=url) return noHeader
        val main=doc.select("main.legal").singleOrNull() ?: return noHeader
        val wrap=article.parent()?.takeIf { it.parent()===main && it.hasClass("legal__wrap") } ?: return noHeader
        val titleNode=article.children().singleOrNull { it.`is`("h1.legal__title") } ?: return noHeader
        if(!visible(titleNode) || titleNode.children().isNotEmpty() || titleNode.ownText()!=title) return noHeader
        val nav=wrap.children().singleOrNull { it.`is`("nav.legal__tabs") } ?: return noHeader
        if(article.previousElementSibling()!==nav || !visible(nav) || nav.attr("aria-label")!="নীতিমালা") return noHeader
        val current=nav.select(".is-active,[aria-current]").singleOrNull() ?: return noHeader
        if(current.parent()!==nav || !current.hasClass("is-active") || current.attr("aria-current")!="page" ||
            route(current)!=url || current.ownText()!=title) return noHeader

        val occurrences=nav.select("a[href]").mapNotNull(::route).groupingBy { it }.eachCount()
        val tabs=nav.children().mapNotNull { a ->
            val target=route(a) ?: return@mapNotNull null
            if(!a.`is`("a.legal__tab[href]") || !visible(a) || a.children().isNotEmpty() ||
                a.hasAttr("download") || a.hasAttr("ping") || a.hasAttr("role") || a.hasAttr("tabindex") ||
                a.hasAttr("target") && a.attr("target")!="_self" || occurrences[target]!=1) return@mapNotNull null
            val label=a.ownText().takeIf { it.length in 1..120 } ?: return@mapNotNull null
            PolicyTab(target,label)
        }
        if(tabs.singleOrNull { it.url==url }?.label!=title) return noHeader
        // Ambiguous duplicate labels do not become two indistinguishable actions.
        return PolicyHeader(tabs.filter { link -> tabs.count { it.label==link.label }==1 }.takeIf {
            it.any { link -> link.url==url }
        }.orEmpty())
    }

    /** Revalidate the complete path for every navigation, refresh or restored screen.
     * The cache lives for this single read only: even a cycle needs at most three anonymous GETs. */
    fun read(path:List<PolicyVisit>,load:(String)->PublicPolicy,expectedRoot:PolicyTab?=null):PolicyReading {
        if(path.isEmpty() || path.size>maxVisits || path.any { it.tab.url !in documents }) return PolicyReading(null)
        val checked=mutableMapOf<String,PublicPolicy>()
        fun get(url:String)=checked.getOrPut(url) { load(url) }.takeIf { it.url==url && !it.header.conflictingDocument }
        var current=get(path.first().tab.url) ?: return PolicyReading(null)
        // A course-linked root needs the same identity proof as a linked tab. Settings may
        // continue to read its explicitly chosen legacy document without a validated tab bar.
        if(expectedRoot!=null && (expectedRoot.url!=current.url || expectedRoot.label!=current.title ||
            current.header.tabs.singleOrNull {it.url==current.url}!=expectedRoot)) return PolicyReading(null)
        for(visit in path.drop(1)) {
            val link=visit.tab
            if(current.header.tabs.singleOrNull { it.url==link.url }!=link) return PolicyReading(null)
            val target=get(link.url) ?: return PolicyReading(null)
            if(target.title!=link.label || target.header.tabs.singleOrNull { it.url==link.url }!=link)
                return PolicyReading(null)
            current=target
        }
        return PolicyReading(current)
    }

    /** Keep a separate reading position for each visit, even when the same document is revisited. */
    fun enter(history:List<PolicyVisit>,link:PolicyTab,item:Int,offset:Int):List<PolicyVisit> {
        val next=history.toMutableList()
        next[next.lastIndex]=next.last().copy(item=item,offset=offset)
        next.add(PolicyVisit(link))
        if(next.size>maxVisits) {
            // Three possible documents guarantee an early loop. Compact that oldest loop without
            // creating a new edge or losing the original Settings root / its incoming identity.
            for(end in 1..documents.size) {
                val start=(0 until end).firstOrNull { next[it].tab.url==next[end].tab.url } ?: continue
                next[end]=next[end].copy(tab=next[start].tab)
                next.subList(start,end).clear()
                break
            }
        }
        return next
    }
}
