package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

internal object CampaignFaqFixture {
    fun choice(slug:String="seerah-shikkha")=CampaignChoice(Site.ROOT+"/scholarship/course/"+slug,"Sample",17,23)
    fun main(slug:String="seerah-shikkha"):Element {
        val s=slug=="seerah-shikkha"
        val group=if(s) "ssp-faq" else "qsp-faq"
        val tag=if(s) "section" else "div"
        val list=if(s) "faq" else "home-faq__list"
        val item=if(s) "faq__item" else "home-faq__item"
        val q=if(s) "faq__question" else "home-faq__q"
        val a=if(s) "faq__answer" else "home-faq__a"
        val icon=if(s) "faq__icon" else "home-faq__icon"
        val header=if(s) "দাতাদের সাধারণ প্রশ্ন" else "স্কলারশিপের প্রশ্নোত্তর"
        return Jsoup.parse("""<main><$tag class="$group"><h2>$header</h2><div class="$list"><details name="$group" class="$item" open><summary class="$q">Sample question A<span class="$icon" aria-hidden="true"><svg><path d="M1 1"></path></svg></span></summary><p class="$a">Sample answer A</p></details><details name="$group" class="$item"><summary class="$q">Sample question B</summary><p class="$a">Sample answer B</p></details></div></$tag></main>""").select("main").single()
    }
}
