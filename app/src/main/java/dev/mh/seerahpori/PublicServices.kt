package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

data class PolicySection(val title:String,val lines:List<String>)
data class PublicPolicy(val url:String,val title:String,val lead:String,val updated:String,val sections:List<PolicySection>)
data class PracticeOption(val title:String,val description:String)
data class PracticeInfo(val title:String,val lead:String,val difficulties:List<PracticeOption>,val lengths:List<PracticeOption>,val warning:String)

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
        return PublicPolicy(url,value(article,"h1.legal__title"),value(article,"p.legal__lead"),
            value(article,"p.legal__updated"),body)
    }
    fun practice(doc:Document):PracticeInfo {
        val main=required(doc,"main.cq")
        val form=required(main,"form.cq-setup")
        require(form.attr("method").equals("post",true))
        fun options(selector:String,expected:Int):List<PracticeOption> {
            val items=required(form,selector).select("button")
            require(items.size==expected)
            return items.map { PracticeOption(value(it,"strong"),value(it,"span")) }
                .also { require(it.map { option -> option.title }.distinct().size==expected) }
        }
        return PracticeInfo(value(main,".cq-hero__title"),value(main,".cq-hero__lead"),
            options(".cq-tiles--4",4),options(".cq-tiles--3",3),value(form,".cq-note"))
    }
}
