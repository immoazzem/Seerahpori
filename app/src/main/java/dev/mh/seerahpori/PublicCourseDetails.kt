package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

data class PublicFaq(val question:String,val answer:String)
data class PointSection(val title:String,val items:List<String>)
data class PublicLesson(val title:String,val number:String,val free:Boolean,val preview:String?,val advertisesHomework:Boolean=false)
data class PublicModule(val title:String,val meta:String,val lessons:List<PublicLesson>)
data class BundleEntry(val title:String,val price:String,val meta:String,val url:String?)
data class PublicBundleIntro(val title:String,val paragraphs:List<String>,val introducesItems:Boolean)
data class PublicInstructor(val name:String,val designation:String="",val biography:List<String> = emptyList())
data class PublicCourseCategoryLink(val url:String,val title:String)
data class PublicCourseDetail(val url:String,val title:String,val bundle:Boolean,val category:String="",val overview:List<String> = emptyList(),val instructors:List<PublicInstructor> = emptyList(),val stats:List<String> = emptyList(),val points:List<PointSection> = emptyList(),val modules:List<PublicModule> = emptyList(),val included:List<BundleEntry> = emptyList(),val faq:List<PublicFaq> = emptyList(),val price:String="",val original:String="",val savings:String="",val bonus:List<String> = emptyList(),val relatedBundle:String?=null,val bundleIntros:List<PublicBundleIntro> = emptyList(),val hasPublishedCouponEntry:Boolean=false,val primaryFreePreview:String?=null,val headerCategory:PublicCourseCategoryLink?=null,val introduction:PublicCourseIntroduction?=null,val paymentNotice:String?=null,val offerWindow:PublicCourseOfferWindow?=null,val refundPolicy:PolicyTab?=null,val bundleComparison:PublicBundleComparison?=null,val advertisesAccessGuide:Boolean=false,val advertisesBundleSummary:Boolean=false)
data class PublicHelpInfo(val faq:List<PublicFaq>,val phone:String,val address:String, val support:List<PublicSupportAction> = emptyList())

private fun Element.readText(css:String,limit:Int=240)=selectFirst(css)?.text()?.trim()?.take(limit).orEmpty()
private fun Element.readTexts(css:String,limit:Int=240)=select(css).map { it.text().trim().take(limit) }.filter { it.isNotBlank() }
private fun Element.readFaq(item:String,question:String,answer:String)=select(item).mapNotNull {
    val q=it.readText(question); val a=it.readText(answer,1000)
    if(q.isBlank() || a.isBlank()) null else PublicFaq(q,a)
}

private fun publicResponse(url:String):org.jsoup.Connection.Response {
    val reply=Jsoup.connect(url).userAgent("Seerahpori Study/0.5 public discovery")
        .header("Accept","text/html").header("Cache-Control","no-cache")
        .followRedirects(false).timeout(18000).maxBodySize(2*1024*1024).execute()
    check(reply.statusCode()==200 && reply.url().toExternalForm()==url)
    check(reply.contentType()?.startsWith("text/html",ignoreCase=true)==true)
    return reply
}

private fun publicGet(url:String):Document=publicResponse(url).parse()

object PublicCourseDetails {
    /** Only a known public preview, on the bounded cookie-free discovery transport. */
    internal fun previewPage(url:String):Document {
        require(Student.preview(url)!=null)
        return publicGet(url)
    }

    internal fun guestEnrollmentPage(course:PublicCourseDetail):Document {
        require(!course.bundle && course.advertisesAccessGuide && PublicCourseRoutes.detail(course.url)==course.url && course.url.startsWith(Site.CATALOG+"/"))
        return publicGet(course.url+"/checkout")
    }

    internal fun bundleOrderPage(bundle:PublicCourseDetail):Document {
        require(bundle.bundle && bundle.advertisesBundleSummary && bundle.url==PublicCampaign.BUNDLE)
        return publicGet(bundle.url+"/checkout")
    }

    fun fetch(url:String):Document {
        require(PublicCourseRoutes.detail(url)==url)
        return publicGet(url)
    }

    /** Same anonymous course GET as before; do not invent time from the rendered countdown. */
    fun load(url:String):PublicCourseDetail {
        require(PublicCourseRoutes.detail(url)==url)
        val response=publicResponse(url)
        val clock=CourseFeeClock.capture(java.time.Instant.now(),response.header("Date"),response.header("Age"),android.os.SystemClock::elapsedRealtimeNanos)
        return parseTimed(url,response.parse(),clock)
    }

    /** Only existing app-supported public previews, advertised as free by this same course.
     * Unknown URLs stay outline metadata; they are never passed to the player.
     */
    private fun knownPreview(raw:String,courseUrl:String):String? {
        val target=if(raw.startsWith('/') && !raw.startsWith("//")) Site.ROOT+raw else raw
        val course=courses.firstOrNull { it.url==courseUrl } ?: return null
        return course.samples.firstOrNull { course.preview(it)==target }?.let { course.preview(it) }
    }

    /** Only visible, published fields of the course header and named instructor cards.
     * Extract plain text, not rich markup, links, structured data, or embedded player content.
     * The HTTP document is already size-limited. Do not silently cut a paragraph at 600 characters.
     */
    private fun visibleText(element:Element):String {
        fun hidden(node:Element)=node.hasAttr("hidden") || node.hasAttr("inert") ||
            node.attr("aria-hidden").equals("true",ignoreCase=true)
        if(hidden(element) || element.parents().any(::hidden)) return ""
        val clean=element.clone()
        clean.select("script,style,template,noscript,form,button,input,select,textarea,iframe,svg,[hidden],[inert],[aria-hidden=true]").remove()
        return clean.text().trim()
    }

    private fun readings(body:Element):Pair<List<String>,List<PublicInstructor>> {
        val header=body.children().firstOrNull { it.tagName()=="header" && it.hasClass("course-head") }
        val overview=header?.children()?.filter { it.tagName()=="p" && it.hasClass("course-head__desc") }
            ?.map(::visibleText)?.filter(String::isNotBlank).orEmpty()
        val instructors=body.children().asSequence()
            .filter { it.tagName()=="section" && it.hasClass("course-block") }
            .flatMap { it.children().asSequence().filter { list -> list.hasClass("instructors") } }
            .flatMap { it.children().asSequence().filter { card -> card.hasClass("instructor") } }
            .mapNotNull { card ->
                val fields=card.children().firstOrNull { it.hasClass("instructor__body") }?.children()
                    ?: return@mapNotNull null
                fun field(cls:String)=fields.filter { it.hasClass(cls) }.map(::visibleText).filter(String::isNotBlank)
                val name=field("instructor__name").firstOrNull() ?: return@mapNotNull null
                PublicInstructor(name,field("instructor__designation").firstOrNull().orEmpty(),field("instructor__bio"))
            }.toList()
        return overview to instructors
    }

    /** Named bundle introductions only. Nested item lists, price arithmetic and campaign copy
     * do not belong to these paragraphs. An ambiguous section never replaces a missing one. */
    private fun bundleReadings(main:Element):List<PublicBundleIntro> {
        val body=main.selectFirst(".course-main") ?: return emptyList()
        val sections=body.children().mapNotNull { block ->
            if(block.tagName()!="section" || !block.hasClass("course-block")) return@mapNotNull null
            val label=block.attr("aria-labelledby")
            val includes=when(label) {
                "about-heading" -> false
                "includes-heading" -> true
                else -> return@mapNotNull null
            }
            val children=block.children()
            val heading=children.singleOrNull {
                it.tagName()=="h2" && it.hasClass("course-block__title") && it.id()==label
            } ?: return@mapNotNull null
            val title=visibleText(heading)
            val paragraphs=children.dropWhile { it!==heading }.drop(1)
                .filter { it.tagName()=="p" && it.hasClass("course-block__text") }
                .map(::visibleText).filter(String::isNotBlank)
            if(title.isBlank() || paragraphs.isEmpty()) null else PublicBundleIntro(title,paragraphs,includes)
        }
        val counts=sections.groupingBy { it.introducesItems }.eachCount()
        return sections.filter { counts[it.introducesItems]==1 }
    }

    /** Course and bundle price cards share this verified widget. A visible, enabled toggle is evidence
     * of a place to enter a code, never of a code, a discount, eligibility or a final price.
     * No URL, form, input, embedded state or code value is read from the coupon widget. */
    private fun hasPublishedCouponEntry(main:Element, card:Element?):Boolean {
        if(card==null || main.select("aside.course-aside > .price-card").singleOrNull()!==card) return false
        val toggle=card.children().filter { it.hasClass("enroll") }
            .flatMap { enroll -> enroll.children().filter { it.hasClass("enroll__coupon") } }
            .flatMap { widget -> widget.children().filter { it.tagName()=="button" && it.hasClass("coupon__toggle") } }
            .singleOrNull() ?: return false
        // The official control includes a decorative SVG next to its direct text.
        // Never treat a nested label, link or form field as the published prompt.
        val decorativeOnly=toggle.children().all { child ->
            child.tagName()=="svg" && child.attr("aria-hidden").equals("true",true) && child.text().isBlank()
        }
        if(!toggle.attr("type").equals("button",ignoreCase=true) || !decorativeOnly ||
            toggle.ownText()!="কুপন কোড আছে?") return false
        return activeControl(toggle)
    }

    internal fun activeControl(element:Element):Boolean =
        (sequenceOf(element)+element.parents().asSequence()).none { node ->
            val style=node.attr("style").lowercase().replace(Regex("\\s+"),"")
            node.tagName() in setOf("template","noscript","form") || node.hasAttr("hidden") ||
                node.hasAttr("inert") || node.hasAttr("disabled") ||
                node.attr("aria-hidden").equals("true",true) || node.attr("aria-disabled").equals("true",true) ||
                "display:none" in style || "visibility:hidden" in style
        }

    // Only the named, direct public course-header link is a navigation affordance.
    // Do not interpret arbitrary category badges or look-alike URLs.
    private fun headerCategory(main:Element):PublicCourseCategoryLink? {
        val layout=main.children().singleOrNull { it.hasClass("course-layout") } ?: return null
        val body=layout.children().singleOrNull { it.hasClass("course-main") } ?: return null
        val head=body.children().singleOrNull { it.tagName()=="header" && it.hasClass("course-head") } ?: return null
        val link=head.children().singleOrNull { it.hasClass("course-head__category") } ?: return null
        if(link.tagName()!="a" || !activeControl(link) || link.children().isNotEmpty()) return null
        val title=visibleText(link)
        if(title.length !in 1..100 || title!=link.ownText().trim()) return null
        val route=PublicCourseCategories.route(link.attr("href"))?.takeUnless { it==Site.CATALOG } ?: return null
        return PublicCourseCategoryLink(route,title)
    }

    // These are the provider's two primary placements, not a claim of enrollment or permission
    // to open an arbitrary lesson. The public outline independently confirms the exact destination.
    private const val positiveCount="[0-9০-৯]*[1-9১-৯][0-9০-৯]*"
    private val freeCountLabel=Regex("${positiveCount}টি ফ্রি ক্লাস দেখুন")
    private val freePriceLabel=Regex("ফ্রি ডেমো ক্লাস দেখুন(?:\\s*${positiveCount}টি ক্লাস একদম ফ্রি)?")

    private fun primaryFreePreview(main:Element,url:String,modules:List<PublicModule>):String? {
        val layout=main.children().singleOrNull { it.hasClass("course-layout") } ?: return null
        val body=layout.children().singleOrNull { it.hasClass("course-main") } ?: return null
        val header=body.children().filter { it.tagName()=="p" && it.hasClass("enrolled-count") }
            .flatMap { row -> row.children().filter { it.tagName()=="a" && it.hasClass("enrolled-count__free") } }
        val card=layout.select("aside.course-aside > .price-card > a.free-demo").filter {
            it.parent()?.parent()?.parent()===layout
        }
        if(header.size>1 || card.size>1) return null
        val targets=mutableListOf<String>()
        header.singleOrNull()?.let { action ->
            if(!activeControl(action) || !freeCountLabel.matches(visibleText(action))) return null
            targets+=knownPreview(action.attr("href"),url) ?: return null
        }
        card.singleOrNull()?.let { action ->
            val label=action.children().singleOrNull { it.hasClass("free-demo__text") } ?: return null
            if(!activeControl(label) || !freePriceLabel.matches(visibleText(label))) return null
            targets+=knownPreview(action.attr("href"),url) ?: return null
        }
        val target=targets.distinct().singleOrNull() ?: return null
        // An unrelated/sibling outline, a hidden action, and duplicate matches cannot corroborate it.
        val rows=body.select("details.curriculum__module li.curriculum__lesson.is-free a.curriculum__watch")
        if(rows.count { activeControl(it) && knownPreview(it.attr("href"),url)==target }!=1) return null
        return target.takeIf { modules.sumOf { module -> module.lessons.count { it.free && it.preview==target } }==1 }
    }

    /** Collapsed details still publish their children on expand. Hidden/inert rows don't. */
    private fun outlineText(parent:Element,selector:String,limit:Int):String {
        val field=parent.select(selector).singleOrNull()?.takeIf(::activeControl) ?: return ""
        val clean=field.clone()
        clean.getAllElements().filter { it!==clean && !activeControl(it) }.forEach { it.remove() }
        return visibleText(clean).take(limit)
    }

    fun parse(url:String,doc:Document):PublicCourseDetail = parseTimed(url,doc,
        CourseFeeClock.capture(java.time.Instant.now(),null,null,System::nanoTime))

    private fun parseTimed(url:String,doc:Document,clock:CourseFeeClock):PublicCourseDetail {
        require(PublicCourseRoutes.detail(url)==url)
        doc.selectFirst("link[rel=canonical][href]")?.attr("href")?.let {
            check(PublicCourseRoutes.detail(it)==url)
        }
        val main=checkNotNull(doc.selectFirst("main"))
        val title=main.readText(".course-head__title")
        check(title.isNotBlank())
        val bundle=url.startsWith(Site.ROOT+"/bundles/")
        val points=main.select("section.course-block.course-points").mapNotNull { node ->
            val heading=node.readText(".course-block__title")
            val rows=node.readTexts(".course-points__item")
            if(heading.isBlank() || rows.isEmpty()) null else PointSection(heading,rows)
        }
        val modules=if(bundle) emptyList() else main.select("details.curriculum__module").filter(::activeControl).mapNotNull { node ->
            val heading=outlineText(node,".curriculum__title",240).ifBlank { return@mapNotNull null }
            val lessons=node.select("li.curriculum__lesson").filter {
                activeControl(it) && it.closest("details.curriculum__module")===node
            }.mapNotNull lesson@{ item ->
                val label=outlineText(item,".curriculum__lesson-title",240).ifBlank { return@lesson null }
                val free=item.hasClass("is-free")
                val watch=if(free) item.select("a.curriculum__watch").singleOrNull()?.takeIf {
                    activeControl(it) && !it.hasAttr("download") && !it.hasAttr("onclick")
                } else null
                val preview=watch?.let { knownPreview(it.attr("href"),url) }
                PublicLesson(label,outlineText(item,".curriculum__lesson-no",80),free,preview,
                    doc.location()==url && PublicHomeworkBadge.present(item))
            }
            PublicModule(heading,outlineText(node,".curriculum__meta",120),lessons)
        }
        val included=if(!bundle) emptyList() else main.select("a.bundle-course__link,a.bundle-book").mapNotNull { node ->
            val course=node.hasClass("bundle-course__link")
            val prefix=if(course) ".bundle-course__" else ".bundle-book__"
            val label=node.readText(prefix+"title").ifBlank { return@mapNotNull null }
            val raw=node.attr("href")
            val link=if(course) PublicCampaign.fromBundle(url,raw) ?: PublicCourseRoutes.detail(raw)?.takeIf { it.startsWith(Site.CATALOG+"/") }
                else PublicBookRoutes.detail(raw)
            BundleEntry(label,node.readText(prefix+"price",80),node.readText(prefix+"lessons",80),link)
        }
        val card=main.selectFirst(".price-card")
        val related=PublicCourseRoutes.relatedBundle(url,card?.selectFirst("a.price-card__bundle[href]")?.attr("href"))
        val (overview,instructors)=if(bundle) emptyList<String>() to emptyList<PublicInstructor>()
            else readings(main.selectFirst(".course-main") ?: main)
        val label=main.select(".course-head__category").singleOrNull()?.takeIf(::activeControl)?.let(::visibleText)?.take(80).orEmpty()
        return PublicCourseDetail(url,title,bundle,label,
            overview,instructors,main.readTexts(".curriculum-stats li",120),
            points,modules,included,main.readFaq("details.faq__item",".faq__question",".faq__answer"),
            card?.readText(".price-card__final",80).orEmpty(),card?.readText(".price-card__original",80).orEmpty(),
            card?.readText(".price-card__save",160).orEmpty(),card?.readTexts(".price-card__features li").orEmpty(),related,
            bundleIntros=if(bundle) bundleReadings(main) else emptyList(),
            hasPublishedCouponEntry=hasPublishedCouponEntry(main,card),
            primaryFreePreview=if(bundle) null else primaryFreePreview(main,url,modules),
            headerCategory=if(bundle) null else headerCategory(main),
            introduction=if(bundle) null else PublicCourseIntroduction.read(url,doc,::activeControl),
            paymentNotice=if(bundle) null else PublicCoursePaymentNotice.read(url,doc,card,::activeControl),
            offerWindow=if(bundle) null else OrdinaryCourseOffers.read(url,doc,card,clock),
            refundPolicy=if(bundle) null else CourseRefundSource.link(url,doc),
            bundleComparison=if(bundle) PublicBundleComparison.read(url,doc,title) else null,
            advertisesAccessGuide=!bundle && CourseEnrollmentGuide.advertised(url,doc),
            advertisesBundleSummary=bundle && BundleOrderSummary.advertised(url,doc))
    }
}

object PublicHelp {
    const val ROOT=Site.ROOT+"/"
    fun fetch():Document=publicGet(ROOT)
    fun parse(doc:Document):PublicHelpInfo {
        val main=checkNotNull(doc.selectFirst("main"))
        val faq=main.readFaq("details.home-faq__item",".home-faq__q",".home-faq__a")
        val phone=main.select("section.contact-cta a.contact-cta__value[href]").map { it.attr("href") }
            .firstOrNull { Regex("tel:\\+?[0-9]{7,16}").matches(it) }?.removePrefix("tel:").orEmpty()
        val address=main.readText("section.contact-cta .contact-cta__address",400)
        check(faq.isNotEmpty() || phone.isNotBlank() || address.isNotBlank())
        return PublicHelpInfo(faq,phone,address,PublicSupportRoutes.actions(main))
    }
}
