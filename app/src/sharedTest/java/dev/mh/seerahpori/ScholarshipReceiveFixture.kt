package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/** Synthetic, invented public metadata; no real form, hidden identifier or contact value. */
open class ScholarshipReceiveFixture {
    protected val path="/scholarship/apply/course/example"
    protected val url=Site.ROOT+path
    protected val choice=ScholarshipGuideChoice(url,"Example","Offer is open")
    protected fun card(target:String, title:String="Example")="""<li class="sch-card"><h3 class="gift-card__title">$title</h3><p class="sch-seats">Offer is open</p><p class="sch-card__price">List price</p><a class="sch-card__cta" href="$target">আবেদন করুন</a></li>"""
    protected fun catalog(cards:String)=PublicDiscovery.parse(Site.SCHOLARSHIP_APPLY,Jsoup.parse("""<main><section class="sch-hero"><h1 class="sch-hero__title">Scholarships</h1><p class="sch-hero__lead">Public</p><a class="sch-tabs__tab is-active" href="/scholarship?tab=apply">Receive</a></section><section class="sch-products"><ul>$cards</ul></section></main>""", Site.SCHOLARSHIP_APPLY))
    protected fun field(id:String,control:String,help:String="")="""<div class="checkout-field ssp-field"><label class="checkout-field__label" for="ssp-$id">Label $id</label>$control$help</div>"""
    protected fun input(id:String,kind:String)="""<input type="$kind" id="ssp-$id" value="do-not-copy-form-value">"""
    protected fun detail(page:String=url):Document {
        val stages=listOf("Profile","Education","Background","Consent").mapIndexed { i,name ->
            val current=if(i==0) "class='is-now' aria-current='step'" else ""
            "<li $current><span>"+(i+1)+"</span><em>$name</em></li>" }.joinToString("")
        return Jsoup.parse("""<main><a class="checkout__back" href="/scholarship?tab=apply">Back</a>
            <section class="checkout-card ssp-form" aria-labelledby="sch-apply-form"><h2 id="sch-apply-form">Application</h2><ol class="ssp-stepper">$stages</ol>
            <form class="checkout-form" action="/not-a-read-route"><input type="hidden" value="never-copy-hidden">
            ${field("name",input("name","text"),"<p class='checkout-field__hint'>Name guidance</p>")}
            ${field("phone",input("phone","tel"),"<p class='checkout-field__hint'>Phone guidance</p>")}
            ${field("email",input("email","email"),"<p class='checkout-field__hint'>Email guidance</p>")}
            <label class="ssp-tick"><input type="checkbox"><span>Use the same number</span></label>
            ${field("whatsapp",input("whatsapp","tel"))}
            ${field("district","<select id='ssp-district'><option value=''>Choose</option><option value='a'>North</option><option value='b'>South</option></select>")}
            <div class="ssp-form__nav"><button type="button">পরের ধাপ</button></div></form></section>
            <aside class="checkout-summary" aria-labelledby="sch-apply-summary"><h2 id="sch-apply-summary">Selected course</h2>
            <div class="checkout-summary__course"><p class="checkout-summary__name"><span class="gift-kind">কোর্স</span>Example</p><span class="sch-summary__price">List price</span></div>
            <p class="sch-seats">Offer is open।</p><p class="checkout-field__hint">Published award information</p></aside></main>""",page)
    }

}
