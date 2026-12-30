package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/** Entirely synthetic public catalog. The text of a numbered step is not shipped in the app. */
internal object ScholarshipShelfFixture {
    const val giveHeading="যেটির স্কলারশিপ দিতে চান"
    const val receiveHeading="যেটির জন্য আবেদন করবেন"
    fun page(route:String, mode:String="listed"):Document {
        val give=route==Site.SCHOLARSHIP
        val steps=if(give) listOf("Choose a specimen","Set the example count","The publisher checks the sample")
            else listOf("Choose a specimen","Describe a practice request","If accepted, await the sample notice")
        val labels=if(mode=="revised") listOf("Read the revised instructions","Check the revised terms") else steps
        val actualHeading=if(give != (mode=="mixed")) giveHeading else receiveHeading
        fun tab(isGive:Boolean):String {
            val here=give==isGive
            val href=if(isGive) "/scholarship" else "/scholarship?tab=apply"
            val label=if(isGive) "স্কলারশিপ দিন" else "স্কলারশিপ নিন"
            return "<a class='sch-tabs__tab"+(if(here) " is-active' aria-current='page'" else "'")+" href='"+href+"'>"+label+"</a>"
        }
        val rows=labels.mapIndexed { i,line -> "<li><span>"+("১২৩"[i])+"</span>"+line+"</li>" }.joinToString("")
        val list=if(mode=="withdrawn") "" else "<ol class='sch-steps'>"+rows+"</ol>"
        val notice=if(give) "" else "<p class='sch-selection'>Synthetic selection notice</p>"
        val document=Jsoup.parse("""<main>
            <section class='sch-hero'><div class='sch-hero__inner'><nav class='sch-tabs'>${tab(true)}${tab(false)}</nav>
              <h1 class='sch-hero__title'>Scholarship shelf</h1><p class='sch-hero__lead'>Example public information.</p></div></section>
            <section class='sch-products' id='products' aria-labelledby='sch-products-title'>
            <div class='sch-products__head'><h2 id='sch-products-title' class='gift-section__title'>$actualHeading</h2>$list</div>
            $notice<ul class='sch-grid'><li class='sch-card'><h3 class='gift-card__title'>Sample course</h3>
            <span class='${if(give) "sch-share" else "sch-seats"}'>Sample availability</span><div class='sch-card__price'>৳১০</div>
            </li></ul></section></main>""",if(mode=="elsewhere") Site.WORKSHOPS else route)
        if(mode=="duplicate") document.selectFirst(".sch-products__head")!!.append(list)
        return document
    }
}
