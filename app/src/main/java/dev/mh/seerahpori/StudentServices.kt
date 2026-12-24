package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.text.Normalizer

data class AffiliateStep(val number:String,val text:String)
data class AffiliateProduct(val kind:String,val title:String,val displayedCommission:String)
data class AffiliateQuestion(val question:String,val answer:String)
sealed interface StudentServiceView { val url:String }
data class AffiliateIntroduction(
    val title:String,val lead:String,val note:String,val steps:List<AffiliateStep>,
    val productHint:String,val products:List<AffiliateProduct>,val questions:List<AffiliateQuestion>,
    val applicationAdvertised:Boolean
):StudentServiceView { override val url=StudyRoutes.AFFILIATE }
data class EmptySessionAvailability(
    val title:String,val subtitle:String,val emptyTitle:String,val explanation:String,
    val how:String,val steps:List<String>,val browseCourses:Boolean,val myCourses:Boolean
):StudentServiceView { override val url=StudyRoutes.SESSIONS }
/** No personal identifiers or arbitrary provider text are retained for this state. */
data object NoScholarshipRequests:StudentServiceView { override val url=StudyRoutes.SCHOLARSHIP_REQUESTS }
data class UnverifiedStudentService(override val url:String):StudentServiceView

/** Observed read-only service entries only. No dynamic referrals, form fields, application
 * destinations, booking slots, balances, payouts, user identifiers or eligibility claims. */
object StudentServices {
    fun allowed(url:String)=url==StudyRoutes.GIFTS || url==StudyRoutes.AFFILIATE || url==StudyRoutes.SESSIONS || url==StudyRoutes.SCHOLARSHIP_REQUESTS
    private fun normal(value:String)=Normalizer.normalize(value.trim(),Normalizer.Form.NFC)
    private fun required(root:Element,selector:String):Element =
        root.select(selector).singleOrNull() ?: error("Service layout not verified")
    private fun label(root:Element,selector:String,limit:Int=1500)=required(root,selector).text().trim()
        .also { check(it.isNotBlank() && it.length<=limit) }
    private fun exact(raw:String,path:String)=raw==path || raw==Site.ROOT+path
    private fun section(main:Element,title:String):Element {
        return main.children().filter { child ->
            child.tagName()=="section" && child.hasClass("aff-section") &&
                child.children().any { it.tagName()=="h2" && it.hasClass("aff-section__title") && normal(it.text())==normal(title) }
        }.singleOrNull() ?: error("Affiliate section missing")
    }
    private fun affiliate(main:Element):AffiliateIntroduction {
        val hero=main.children().filter { it.tagName()=="section" && it.hasClass("aff-hero") }.singleOrNull()
            ?: error("Affiliate introduction not verified")
        val how=section(main,"কীভাবে কাজ করে")
        val earn=section(main,"যেগুলো শেয়ার করে আয় করবেন")
        val faq=section(main,"সাধারণ প্রশ্ন")
        val steps=required(how,"ol.aff-steps").children().map { item ->
            check(item.tagName()=="li" && item.hasClass("aff-step"))
            AffiliateStep(label(item,".aff-step__no",30),label(item,".aff-step__text"))
        }
        check(steps.size in 1..30)
        val products=required(earn,"ul.aff-earn").children().map { item ->
            check(item.tagName()=="li" && item.hasClass("aff-earn__item"))
            AffiliateProduct(label(item,".aff-product__kind",100),label(item,".aff-earn__title",240),
                label(item,".aff-earn__amount",100))
        }
        check(products.size in 1..100)
        val questions=required(faq,"div.aff-faq").children().map { item ->
            check(item.tagName()=="details" && item.hasClass("aff-faq__item"))
            AffiliateQuestion(label(item,"summary",500),label(item,"p",3000))
        }
        check(questions.size in 1..40)
        // See the provider's application announcement, but never record or open its action URL.
        val applyHero=hero.select("a.aff-hero__cta[href]").singleOrNull()?.attr("href").orEmpty()
        val applyFaq=faq.select("a.aff-apply[href]").singleOrNull()?.attr("href").orEmpty()
        val announcement=exact(applyHero,"/dashboard/affiliate/apply") && exact(applyFaq,"/dashboard/affiliate/apply")
        return AffiliateIntroduction(label(hero,"h1.aff-hero__title",240),label(hero,"p.aff-hero__lead"),
            label(hero,"p.aff-hero__note"),steps,label(earn,"p.aff-section__hint"),products,questions,announcement)
    }
    private fun sessions(main:Element):EmptySessionAvailability {
        val title=label(main,"h1.my-courses__title",240)
        check(normal(title)==normal("ওয়ান-টু-ওয়ান সেশন"))
        val empty=required(main,".ses-empty")
        val emptyTitle=label(empty,"h2.ses-empty__title",240)
        check(normal(emptyTitle)==normal("এখনো কোনো সেশন চালু হয়নি"))
        check(main.select("form,button").isEmpty()) { "Unverified session controls" }
        val steps=required(empty,".ses-empty__steps").children().map {
            check(it.tagName()=="li" && it.hasClass("ses-empty__step"))
            it.text().trim().also { value -> check(value.isNotBlank() && value.length<=1000) }
        }
        check(steps.size==3)
        val actions=main.select("a.btn[href]")
        check(actions.size==2)
        val browse=actions.singleOrNull { it.hasClass("btn--primary") && exact(it.attr("href"),"/courses") }
        val mine=actions.singleOrNull { it.hasClass("btn--outline") && exact(it.attr("href"),"/dashboard/courses") }
        check(browse!=null && mine!=null)
        return EmptySessionAvailability(title,label(main,"p.my-courses__subtitle"),emptyTitle,
            label(empty,"p.ses-empty__text"),label(empty,"p.ses-empty__how",240),steps,true,true)
    }

    // An empty collection is not proof of no requests. Match the current provider's
    // explicit private empty state and its sole known receive-preview link instead.
    private fun scholarship(main:Element):StudentServiceView {
        val header=required(main,"header.my-courses__head")
        val empty=required(main,"p.my-books__none")
        check(main.childrenSize()==2 && main.children().containsAll(listOf(header,empty)) && main.ownText().isBlank())
        check(main.select("form,button,input,textarea,select,table,ul,ol,[role=button]").isEmpty())
        val title=required(header,"h1.my-courses__title")
        val subtitle=required(header,"p.my-courses__subtitle")
        val info=title.parent()
        check(info!=null && info.tagName()=="div" && info.parent()==header && subtitle.parent()==info)
        check(header.childrenSize()==2 && info.childrenSize()==2 && header.ownText().isBlank() && info.ownText().isBlank())
        // Do not treat an inactive/template empty-message (or its hidden ancestor) as account evidence.
        check(listOf(empty,title,subtitle).all { it.closest("[hidden],[aria-hidden=true],template")==null })
        check(normal(title.text())==normal("স্কলারশিপ"))
        check(normal(subtitle.text())==normal("আপনার স্কলারশিপের আবেদন আর তার অবস্থা।"))
        check(normal(empty.text())==normal("আপনি এখনো কোনো স্কলারশিপের জন্য আবেদন করেননি।"))
        val link=required(main,"a")
        check(link.parent()==header && link.hasClass("btn") && link.hasClass("btn--primary"))
        check(exact(link.attr("href"),"/scholarship?tab=apply") && normal(link.text())==normal("নতুন আবেদন"))
        return NoScholarshipRequests
    }

    fun parse(url:String,doc:Document):StudentServiceView {
        require(allowed(url))
        if(doc.selectFirst("#login-page-title-contact,#login-page-title")!=null) throw SignInNeeded()
        val main=required(doc,"main.dash")
        return try {
            when(url) {
                StudyRoutes.GIFTS -> GiftCatalogReader.parse(main)
                StudyRoutes.AFFILIATE -> affiliate(main)
                StudyRoutes.SESSIONS -> sessions(main)
                StudyRoutes.SCHOLARSHIP_REQUESTS -> scholarship(main)
                else -> error("Service not allowed")
            }
        } catch(_:IllegalStateException) { UnverifiedStudentService(url) }
    }

    internal fun load(url:String,current:()->Boolean,fetch:(String)->Document=Student::fetch):StudentServiceView {
        require(allowed(url))
        if(!current()) throw SignInNeeded()
        val page=fetch(url)
        if(!current()) throw SignInNeeded()
        val view=parse(url,page)
        if(!current()) throw SignInNeeded()
        return view
    }
}
