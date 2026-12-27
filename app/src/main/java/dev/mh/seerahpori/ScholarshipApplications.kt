package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** Only public listing identity. No applicant, form value, checkout, or request is represented. */
data class ScholarshipGuideChoice(val url:String,val title:String,val seats:String)
internal data class GuideField(val label:String,val hint:String)
internal data class ScholarshipGuide(val choice:ScholarshipGuideChoice,val steps:List<String>,val fields:List<GuideField>,
    val sameLabel:String,val districts:List<String>,val award:String)

internal object ScholarshipApplications {
    private val path=Regex("/scholarship/apply/course/[a-z0-9]+(?:-[a-z0-9]+)*")
    fun url(raw:String):String? {
        val relative=raw.removePrefix(Site.ROOT)
        return if(relative.length<=120 && path.matches(relative)) Site.ROOT+relative else null
    }
    private val hidden=Regex("""(?:^|;)\s*(?:display\s*:\s*none|visibility\s*:\s*(?:hidden|collapse)|content-visibility\s*:\s*hidden)\s*(?:!\s*important\s*)?(?:;|$)""",RegexOption.IGNORE_CASE)
    private fun Element.shown()=(sequenceOf(this)+parents().asSequence()).none {
        it.hasAttr("hidden") || it.hasAttr("inert") || it.attr("aria-hidden").trim().equals("true",true) || hidden.containsMatchIn(it.attr("style"))
    }
    private fun Element.one(css:String)=select(css).singleOrNull()?.takeIf { it.shown() }
        ?: error("Unrecognized public scholarship guide")
    private fun Element.label(limit:Int=250):String {
        require(getAllElements().all { it.shown() })
        return text().trim().also { require(it.length in 1..limit) }
    }
    private fun state(text:String)=text.trim().trimEnd('।','.').trim()
    fun choice(card:Element,title:String,seats:String):ScholarshipGuideChoice?=runCatching {
        val a=card.one("a.sch-card__cta[href]")
        require(!a.hasAttr("disabled") && !a.attr("aria-disabled").equals("true",true) && a.label()=="আবেদন করুন")
        require(card.one(".gift-card__title").label()==title && card.one(".sch-seats").label()==seats)
        ScholarshipGuideChoice(checkNotNull(url(a.attr("href"))),title,seats)
    }.getOrNull()

    /** Always start from the current Receive listing. A changed link, title or availability
     * cannot reuse a previously opened page. Both requests are anonymous first-party GETs. */
    fun load(choice:ScholarshipGuideChoice,catalog:()->DiscoveryInfo={PublicDiscovery.load(Site.SCHOLARSHIP_APPLY)},
             read:(String)->Document=::fetch):ScholarshipGuide {
        require(url(choice.url)==choice.url)
        val current=catalog()
        require(current.route==Site.SCHOLARSHIP_APPLY && current.cards.mapNotNull { it.application }
            .singleOrNull { it.url==choice.url }==choice) { "Scholarship listing changed" }
        return parse(choice,read(choice.url))
    }
    private fun fetch(url:String):Document {
        require(ScholarshipApplications.url(url)==url)
        val r=Jsoup.connect(url).userAgent("Seerahpori Study Android (public reader)")
            .followRedirects(false).timeout(15000).maxBodySize(2_000_000).execute()
        require(r.statusCode()==200 && r.url().toString()==url && r.contentType()?.startsWith("text/html",true)==true)
        return r.parse()
    }
    fun parse(choice:ScholarshipGuideChoice,doc:Document):ScholarshipGuide {
        require(url(choice.url)==choice.url && doc.location()==choice.url)
        val main=doc.one("main")
        require(main.one("a.checkout__back[href]").attr("href")=="/scholarship?tab=apply")
        val panel=main.one("section.ssp-form[aria-labelledby=sch-apply-form]")
        val stages=panel.one("ol.ssp-stepper").children()
        require(stages.size==4 && stages.all { it.shown() && it.normalName()=="li" })
        require(stages.first()!!.hasClass("is-now") && stages.first()!!.attr("aria-current")=="step" &&
            stages.drop(1).all { !it.hasClass("is-now") && !it.hasAttr("aria-current") })
        val steps=stages.map { it.one("em").label(100) }
        require(steps.distinct().size==steps.size)
        val form=panel.one("form.checkout-form")
        val wrappers=form.select("div.ssp-field")
        val spec=listOf("name" to "text","phone" to "tel","email" to "email","whatsapp" to "tel","district" to "select")
        require(wrappers.size==spec.size)
        // Hidden input values and form actions are never inspected. Refuse extra editable
        // controls rather than silently omitting a new question from this first-step guide.
        val controls=form.select("input:not([type=hidden]),select,textarea,button")
        require(controls.size==7 && controls.all { it.shown() && !it.hasAttr("disabled") && !it.attr("aria-disabled").equals("true",true) })
        val fields=spec.mapIndexed { index,(id,kind) ->
            val wrapper=wrappers[index]
            val control=form.one("#ssp-"+id)
            require(control==wrapper.one("input,select") && (if(kind=="select") control.normalName()=="select"
                else control.normalName()=="input" && control.attr("type")==kind))
            val label=wrapper.one("label.checkout-field__label")
            require(label.attr("for")==control.id())
            val hints=wrapper.select("p.checkout-field__hint");require(hints.size<=1)
            GuideField(label.label(120),hints.singleOrNull()?.label(600).orEmpty())
        }
        val tick=form.one("label.ssp-tick")
        val checkbox=tick.one("input[type=checkbox]")
        // Observed detached-number layout is initially unchecked, with its own tel field.
        require(!checkbox.hasAttr("checked"))
        val sameLabel=tick.one("span").label(160)
        require(form.one(".ssp-form__nav button[type=button]").label()=="পরের ধাপ")
        val options=form.one("select#ssp-district").children()
        require(options.size in 2..160 && options.all { it.normalName()=="option" })
        // The empty-value placeholder isn't a district. Read option labels, never the
        // selected value, district codes or an applicant's input.
        require(options[0].hasAttr("value") && options[0].attr("value").isEmpty())
        val districts=options.drop(1).filter { it.shown() && !it.hasAttr("disabled") }.map { it.label(100) }
        require(districts.isNotEmpty() && districts.distinct().size==districts.size)
        val summary=main.one("aside.checkout-summary[aria-labelledby=sch-apply-summary]")
        val name=summary.one(".checkout-summary__name")
        require(name.one(".gift-kind").label()=="কোর্স" && name.getAllElements().all { it.shown() })
        val title=name.clone().apply { select(".gift-kind,.sch-summary__price").remove() }.text().trim()
        require(title==choice.title && state(summary.one(".sch-seats").label())==state(choice.seats))
        return ScholarshipGuide(choice,steps,fields,sameLabel,districts,summary.one("p.checkout-field__hint").label(900))
    }
}
