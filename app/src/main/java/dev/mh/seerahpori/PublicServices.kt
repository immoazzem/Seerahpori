package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

data class PolicySection(val title:String,val lines:List<String>)
data class PublicPolicy(val url:String,val title:String,val lead:String,val updated:String,val sections:List<PolicySection>,
    val header:PolicyHeader=PolicyHeader())
data class PracticeOption(val title:String,val description:String,val defaultSelected:Boolean=false)
data class PracticeInfo(val title:String,val lead:String,val difficulties:List<PracticeOption>,val lengths:List<PracticeOption>,val warning:String,
    val publisherFacts:List<String> = emptyList())

/** Anonymous public GET only. No cookies, account fields, tokens or form actions are retained or submitted. */
object PublicServices {
    private val policies=setOf(Site.POLICY,Site.TERMS,Site.REFUND)
    fun allowed(url:String)=url in policies || url==Site.QUIZ
    fun fetch(url:String):Document {
        require(allowed(url))
        val response=Jsoup.connect(url).userAgent("Seerahpori Study Android (public reader)")
            .followRedirects(false).timeout(15000).maxBodySize(2_000_000).execute()
        require(response.statusCode()==200 && response.url().toString()==url)
        require(response.contentType()?.startsWith("text/html",true)==true)
        return response.parse()
    }
    private fun required(element:Element,selector:String):Element =
        element.select(selector).singleOrNull() ?: error("Public page layout changed")
    private fun normalized(value:String):String = value.trim().also {
        require(it.isNotEmpty() && it.length<=12000) { "Public page text unavailable" }
    }
    private fun value(element:Element,selector:String)=normalized(required(element,selector).text())
    fun policy(url:String,doc:Document):PublicPolicy {
        require(url in policies)
        val article=required(doc,"article.legal__doc")
        val sections=article.children().filter { it.hasClass("legal__section") || it.hasClass("legal__contact") }
        require(sections.size in 2..40 && sections.count { it.hasClass("legal__contact") }==1)
        val body=sections.map { section ->
            val title=value(section,"h2")
            val lines=section.children().flatMap {
                when(it.tagName()) {
                    "h2" -> emptyList()
                    "p" -> listOf(normalized(it.text()))
                    "ul","ol" -> it.children().mapIndexed { i,li ->
                        require(li.tagName()=="li")
                        (if(it.tagName()=="ol") "${i+1}. " else "• ")+normalized(li.text())
                    }
                    // Never turn the contact link into an automatic action.
                    "a" -> { require(section.hasClass("legal__contact")); emptyList() }
                    else -> error("Unknown policy section layout")
                }
            }
            require(lines.isNotEmpty() && lines.size<=100)
            PolicySection(title,lines)
        }
        val title=value(article,"h1.legal__title")
        return PublicPolicy(url,title,value(article,"p.legal__lead"),value(article,"p.legal__updated"),body,
            PolicyNavigation.header(url,doc,article,title))
    }
    // Optional publisher copy, not a verified quota or a promise about a specific attempt.
    private fun practiceFacts(doc:Document,main:Element):List<String> {
        if(doc.location()!=Site.QUIZ ||
            doc.select("head link[rel=canonical]").singleOrNull()?.absUrl("href")!=Site.QUIZ) return emptyList()
        val hero=main.children().singleOrNull { it.`is`("section.cq-hero") } ?: return emptyList()
        val inner=hero.children().singleOrNull { it.`is`("div.cq-hero__inner") } ?: return emptyList()
        val list=inner.children().singleOrNull { it.hasClass("cq-hero__facts") } ?: return emptyList()
        if(list.tagName()!="ul" || list.ownText().isNotBlank() || list.childrenSize() !in 1..8) return emptyList()
        val facts=list.children().map { row ->
            if(row.tagName()!="li" || row.childrenSize()!=0 ||
                (sequenceOf(row)+row.parents().asSequence()).any { n ->
                    n.hasAttr("hidden") || n.hasAttr("inert") || n.hasAttr("style") ||
                    n.attr("aria-hidden").trim().equals("true",true) || n.tagName() in setOf("template","dialog","form","noscript")
                }) return emptyList()
            row.ownText().takeIf { it.isNotBlank() && it.length<=160 } ?: return emptyList()
        }
        return facts.takeIf { it.distinct().size==it.size } ?: emptyList()
    }
    fun practice(doc:Document):PracticeInfo {
        val main=required(doc,"main.cq")
        val form=required(main,"form.cq-setup")
        require(form.attr("method").equals("post",true))
        fun options(selector:String,expected:Int):List<PracticeOption> {
            val items=required(form,selector).children()
            require(items.size==expected)
            return items.map { button ->
                require(button.tagName()=="button" && button.attr("type")=="button" &&
                    button.hasClass("cq-tile") && button.hasClass("cq-tile--size")==(expected==3) &&
                    !button.hasAttr("disabled") && !button.hasAttr("hidden") &&
                    (!button.hasAttr("aria-disabled") || button.attr("aria-disabled")=="false") &&
                    button.select("a,input,select,textarea,button button").isEmpty())
                val pressed=button.attr("aria-pressed")
                require(pressed=="true" || pressed=="false")
                PracticeOption(value(button,"strong"),value(button,"span"),pressed=="true")
            }.also { opts ->
                require(opts.count { it.defaultSelected }==1 && opts.map { it.title }.distinct().size==expected)
            }
        }
        return PracticeInfo(value(main,".cq-hero__title"),value(main,".cq-hero__lead"),
            options(".cq-tiles--4",4),options(".cq-tiles--3",3),value(form,".cq-note"),practiceFacts(doc,main))
    }
}
