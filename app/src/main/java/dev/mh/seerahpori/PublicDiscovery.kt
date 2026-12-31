package dev.mh.seerahpori
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

data class GiftShelfHighlights(val course:GiftCourseLink,val points:List<String>)
data class DiscoveryCard(val title:String,val summary:String,val price:String="",val previousPrice:String="",val planner:ScholarshipOffer?=null,val gift:PublicGiftChoice?=null,val application:ScholarshipGuideChoice?=null,val giftCourse:GiftCourseLink?=null,val highlights:GiftShelfHighlights?=null,val campaign:CampaignChoice?=null)
data class DiscoveryInfo(val route:String,val title:String,val lead:String,val cards:List<DiscoveryCard>,val notices:List<String>,
    val scholarshipSteps:List<String> = emptyList(),val giftDeliveryNotes:Map<String,String> = emptyMap())

/** Read-only public discovery. No checkout, application, personal data or account state is inferred. */
object PublicDiscovery {
    private val routes=setOf(Site.WORKSHOPS,Site.GIFT,Site.SCHOLARSHIP,Site.SCHOLARSHIP_APPLY)
    fun allowed(url:String)=url in routes
    fun load(url:String):DiscoveryInfo=parse(url,fetch(url))
    fun fetch(url:String):Document {
        require(allowed(url))
        val request=Jsoup.connect(url).userAgent("Seerahpori Study Android (public reader)")
            .followRedirects(false).timeout(15000).maxBodySize(2_000_000)
        if(url==Site.GIFT || url==Site.SCHOLARSHIP || url==Site.SCHOLARSHIP_APPLY) request.header("Cache-Control","no-cache")
        val response=request.execute()
        require(response.statusCode()==200 && response.url().toString()==url)
        require(response.contentType()?.startsWith("text/html",true)==true)
        return response.parse()
    }
    private fun required(e:Element,selector:String):Element=e.select(selector).singleOrNull()
        ?: error("Public discovery layout changed")
    private fun clean(value:String)=value.trim().also { require(it.isNotBlank() && it.length<=4000) }
    private fun value(e:Element,selector:String)=clean(required(e,selector).text())
    private fun optional(e:Element,selector:String):String {
        val items=e.select(selector)
        require(items.size<=1)
        return items.singleOrNull()?.text()?.let(::clean).orEmpty()
    }
    fun parse(url:String,doc:Document):DiscoveryInfo {
        require(allowed(url))
        val main=required(doc,"main")
        return when(url) {
            Site.WORKSHOPS -> {
                val hero=required(main,".courses-hero")
                val catalog=required(main,"section.courses")
                val empty=required(catalog,".courses-empty")
                // Only an explicit observed empty state is supported. A novel populated
                // layout must be mapped rather than masquerade as an empty catalog.
                require(catalog.children().singleOrNull()==empty)
                DiscoveryInfo(url,value(hero,".courses-hero__title"),value(hero,".courses-hero__lead"),
                    emptyList(),listOf(value(empty,".courses-empty__title"),value(empty,".courses-empty__hint")))
            }
            Site.GIFT -> {
                val hero=required(main,".gift-hero")
                val choices=PublicGiftCards.choices(doc)
                val courseLinks=PublicGiftCards.courseLinks(doc)
                val cards=main.select("article.gift-offer").map { card ->
                    val title=value(card,".gift-offer__title")
                    val course=courseLinks[card]
                    val highlights=course?.takeIf { it.title==title }?.let { verified ->
                        PublicGiftHighlights.read(doc,card,Site.GIFT).takeIf { it.isNotEmpty() }
                            ?.let { GiftShelfHighlights(verified,it) }
                    }
                    DiscoveryCard(title,optional(card,".gift-offer__summary"),
                        value(card,".gift-price__now"),optional(card,".gift-price__was"),gift=choices[card],giftCourse=course,
                        highlights=highlights)
                }
                require(cards.size in 1..100)
                DiscoveryInfo(url,value(hero,".courses-hero__title"),value(hero,".courses-hero__lead"),cards,emptyList(),
                    giftDeliveryNotes=GiftDeliveryNotes.read(doc,Site.GIFT))
            }
            else -> {
                val hero=required(main,".sch-hero")
                val selected=required(hero,".sch-tabs__tab.is-active")
                val receive=url==Site.SCHOLARSHIP_APPLY
                require(selected.attr("href")==if(receive) "/scholarship?tab=apply" else "/scholarship")
                val products=required(main,".sch-products")
                val elements=products.select("li.sch-card")
                val destinations=if(receive && doc.location()==Site.SCHOLARSHIP_APPLY) elements.flatMap { card ->
                    card.select("a.sch-card__cta[href]").mapNotNull { ScholarshipApplications.url(it.attr("href")) }
                }.groupingBy { it }.eachCount() else emptyMap()
                val campaigns=if(receive) emptyMap() else CampaignCounts.choices(doc,elements)
                val rows=elements.map {
                    val title=value(it,".gift-card__title")
                    val summary=value(it,if(receive) ".sch-seats" else ".sch-share")
                    val guide=if(receive) ScholarshipApplications.choice(it,title,summary)?.takeIf { c -> destinations[c.url]==1 } else null
                    DiscoveryCard(title,summary,value(it,".sch-card__price"),planner=if(receive) null else ScholarshipEstimator.offer(it,title),application=guide,campaign=campaigns[it])
                }
                val count=rows.mapNotNull { it.planner?.url }.groupingBy { it }.eachCount()
                val cards=rows.map { row -> if(row.planner==null || count[row.planner.url]==1) row else row.copy(planner=null) }
                require(cards.size in 1..100)
                DiscoveryInfo(url,value(hero,".sch-hero__title"),value(hero,".sch-hero__lead"),cards,
                    listOfNotNull(optional(products,".sch-selection").takeIf { it.isNotBlank() }),
                    scholarshipSteps=ScholarshipShelfSteps.read(url,doc))
            }
        }
    }
}
