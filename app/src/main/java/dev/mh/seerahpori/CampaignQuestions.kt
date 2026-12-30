package dev.mh.seerahpori

import org.jsoup.nodes.Element

internal data class CampaignFaqRow(val question:String,val answer:String)
internal data class CampaignFaq(val title:String,val entries:List<CampaignFaqRow>,val initiallyOpen:Int)

/** Read only the public accordion inside the already identity-verified campaign main.
 * Do not read contact/actions, application fields or account-specific content. */
internal object CampaignQuestions {
    private data class Layout(val wrapper:String,val list:String,val item:String,val q:String,val a:String,val icon:String,val heading:String)
    private val layouts=mapOf(
        "seerah-shikkha" to Layout("section.ssp-faq","div.faq","faq__item","faq__question","faq__answer","faq__icon","দাতাদের সাধারণ প্রশ্ন"),
        "quran-shikhi" to Layout("div.qsp-faq","div.home-faq__list","home-faq__item","home-faq__q","home-faq__a","home-faq__icon","স্কলারশিপের প্রশ্নোত্তর"))
    private val hidden=Regex("""(?:^|;)\s*(?:display\s*:\s*none|visibility\s*:\s*(?:hidden|collapse)|content-visibility\s*:\s*hidden)\s*(?:!\s*important\s*)?(?:;|$)""",RegexOption.IGNORE_CASE)
    private fun Element.safe()=(sequenceOf(this)+parents().asSequence()).none {
        it.hasAttr("hidden") || it.hasAttr("inert") || it.hasAttr("onclick") || it.hasAttr("disabled") ||
        it.attr("aria-hidden").trim().equals("true",true) || it.attr("aria-disabled").trim().equals("true",true) ||
        it.normalName() in setOf("template","noscript","form") || hidden.containsMatchIn(it.attr("style"))
    }
    private fun Element.unique(css:String)=select(css).single().also { require(it.safe()) }
    fun read(choice:CampaignChoice,main:Element):CampaignFaq?=runCatching {
        val slug=choice.url.substringAfterLast('/')
        val layout=layouts.getValue(slug)
        val box=main.unique(layout.wrapper)
        val heading=box.unique("h2");require(heading.childrenSize()==0 && heading.text()==layout.heading)
        val list=box.unique(layout.list)
        require(list.parent()===box && list.ownText().isEmpty())
        val rows=list.children();require(rows.size in 1..12)
        val group=if(slug=="seerah-shikkha") "ssp-faq" else "qsp-faq"
        val opened=rows.mapIndexedNotNull { i,e->i.takeIf {e.hasAttr("open")} }
        require(opened.size<=1)
        val parsed=rows.map { row->
            require(row.normalName()=="details" && row.hasClass(layout.item) && row.attr("name")==group &&
                row.safe() && row.ownText().isEmpty() && row.children().map {it.normalName()}==listOf("summary","p"))
            val q=row.child(0);val a=row.child(1)
            require(q.hasClass(layout.q) && a.hasClass(layout.a) && q.safe() && a.safe() && a.childrenSize()==0)
            require(q.children().all { icon->icon.normalName()=="span" && icon.hasClass(layout.icon) &&
                icon.attr("aria-hidden")=="true" && icon.text().isBlank() &&
                icon.getAllElements().drop(1).all { it.normalName() in setOf("svg","path") } })
            require(q.childrenSize()<=1)
            val question=q.ownText();val answer=a.text()
            require(question.length in 1..220 && answer.length in 1..1200)
            CampaignFaqRow(question,answer)
        }
        require(parsed.map {it.question}.distinct().size==parsed.size)
        CampaignFaq(heading.text(),parsed,opened.singleOrNull()?:-1)
    }.getOrNull()
}
