package dev.mh.seerahpori

import org.jsoup.nodes.Element

/** A display-only projection: no offer IDs, form actions, sender details or recipient fields. */
internal data class GiftChoice(val kind:String,val title:String,val price:String,val crossedPrice:String?)
internal data class SignedInGiftCatalog(val title:String,val introduction:String,val choiceLabel:String,
                                      val choices:List<GiftChoice>):StudentServiceView {
    override val url=StudyRoutes.GIFTS
}

internal object GiftCatalogReader {
    private val taka=Regex("""৳\s*[০-৯0-9]+(?:,[০-৯0-9]+)*(?:\.[০-৯0-9]{1,2})?""")
    private fun Element.shown()=closest("[hidden],[inert],[aria-hidden=true],template")==null
    private fun Element.child(tag:String,cls:String?=null):Element=children().singleOrNull {
        it.tagName()==tag && (cls==null || it.hasClass(cls))
    } ?: error("Unrecognized gift layout")
    private fun Element.label(limit:Int)=ownText().trim().also {
        check(shown() && childrenSize()==0 && it.length in 1..limit)
    }
    private fun Element.money()=ownText().trim().also { check(shown() && it.length<=48 && taka.matches(it)) }

    fun parse(main:Element):SignedInGiftCatalog {
        check(main.shown() && main.ownText().isBlank() && main.childrenSize()==2)
        val header=main.child("header","my-courses__head")
        val headerInfo=header.child("div")
        check(header.childrenSize()==1 && headerInfo.childrenSize()==2)
        val title=headerInfo.child("h1","my-courses__title").label(180)
        val intro=headerInfo.child("p","my-courses__subtitle").label(700)
        check(title=="উপহার")
        val section=main.child("section","gift-dash")
        check(section.childrenSize()==1 && section.ownText().isBlank())
        val form=section.child("form","gift-quick")
        val step=form.child("p","gift-quick__step")
        val chooser=form.child("div","gift-quick__list")
        check(form.ownText().isBlank() && form.children().all {
            it==step || it==chooser || (it.tagName()=="input" && it.attr("type")=="hidden")
        }) // Skip the hidden fields themselves; their names and values aren't read.
        val label=step.label(300)
        check(chooser.shown() && chooser.attr("role")=="radiogroup" && chooser.attr("aria-label")==label)
        check(chooser.ownText().isBlank() && chooser.childrenSize() in 1..100)
        check(main.select("a,textarea,select,[contenteditable=true],input:not([type=hidden])").isEmpty())
        val choices=chooser.children().map { row ->
            check(row.shown() && row.tagName()=="button" && row.hasClass("gift-quick__item") &&
                row.attr("type")=="button" && row.attr("role")=="radio" && row.attr("aria-checked")=="false" &&
                !row.hasAttr("disabled") && row.attr("aria-disabled")!="true" && row.ownText().isBlank())
            check(row.childrenSize()==3)
            val cover=row.child("span","gift-quick__img")
            val info=row.child("span","gift-quick__info")
            val mark=row.child("span","gift-quick__check")
            check(cover.text().isBlank() && mark.text().isBlank() && info.childrenSize()==3 && info.ownText().isBlank())
            val kind=info.child("small").label(80)
            check(kind=="কোর্স" && cover.hasClass("gift-quick__img--course")) // Other product shapes not observed.
            val name=info.child("strong").label(320)
            val price=info.child("span")
            check(price.childrenSize()<=1 && price.children().all { it.tagName()=="del" && it.childrenSize()==0 })
            GiftChoice(kind,name,price.money(),price.children().singleOrNull()?.money())
        }
        check(main.select("button").size==choices.size && choices.distinctBy { it.kind to it.title }.size==choices.size)
        return SignedInGiftCatalog(title,intro,label,choices)
    }
}
