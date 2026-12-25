package dev.mh.seerahpori

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * One guest-only emulator check for previously host-only HTTPS readers.
 * Uses the production bounded GET/parsers; no login, form starts, reader URLs,
 * media access, claim, enrollment, or checkout. Log only route-family outcomes.
 */
@RunWith(AndroidJUnit4::class)
class PublicGuestMetadataDeviceTest {
    @Test fun loadsPublicBookPolicyAndStudentServiceMetadata() {
        val failures=mutableListOf<String>()
        fun phase(label:String, verify:()->Unit) {
            try {
                verify()
                println("Guest metadata $label: OK")
            } catch (e:Exception) {
                // Do not print page contents, request details or exception messages.
                failures.add("$label: "+e.javaClass.simpleName)
            }
        }

        var books=emptyList<PublicBook>()
        phase("book catalog") {
            val doc=PublicBooks.fetch(Site.BOOKS)
            books=PublicBooks.list(doc)
            val advertised=doc.select("main article.book-card").mapNotNull { card ->
                val url=PublicBookRoutes.detail(card.selectFirst("a.book-card__link")?.attr("href")) ?: return@mapNotNull null
                val sub=card.selectFirst(".book-card__subtitle")?.text().orEmpty()
                if(sub.isEmpty()) null else url to sub
            }
            check(advertised.isNotEmpty())
            check(advertised.all { (url,subtitle) -> books.any { it.url==url && it.subtitle==subtitle } })
            check(books.isNotEmpty())
            check(books.all { it.title.isNotBlank() && PublicBookRoutes.detail(it.url)==it.url })
        }

        fun currentlyFree(price:String)=price.trim().equals("ফ্রি",true) ||
            price.trim().equals("Free",true)
        fun currentlyPaid(price:String)=price.startsWith("৳") &&
            price.drop(1).any { it in '1'..'9' || it in '১'..'৯' }
        val observedSections=mutableSetOf<String>()
        var relatedDestination:Pair<String,String>?=null
        listOf("paid book metadata" to ::currentlyPaid, "free book metadata" to ::currentlyFree).forEach { (label,kind) ->
            phase(label) {
                // Choose only a currently advertised product. Prices and catalog membership are live.
                val book=books.firstOrNull { kind(it.price) && it.subtitle.isNotEmpty() }
                    ?: books.firstOrNull { kind(it.price) } ?: error("No matching public offer")
                val doc=PublicBooks.fetch(book.url)
                val detail=PublicBooks.detail(book.url,doc)
                // Independent source selectors on this live, anonymous page. Never follow an
                // offer control or assert a purchase outcome. No fixed price, format or policy.
                val liveCards=doc.select("main .book-layout > aside.book-layout__side > .book-price-card")
                val liveOffers=liveCards.flatMap { card -> card.children().filter { it.hasClass("book-buy") } }
                    .filter { it.parents().none { parent -> parent.hasAttr("hidden") || parent.attr("aria-hidden")=="true" } &&
                        !it.hasAttr("hidden") && it.attr("aria-hidden")!="true" }
                fun visible(node:org.jsoup.nodes.Element?):String {
                    val e=node?.clone() ?: return ""
                    if(e.hasAttr("hidden") || e.attr("aria-hidden")=="true" || e.hasAttr("inert")) return ""
                    e.select("svg,script,style,form,input,button,a,textarea,select,[hidden],[aria-hidden=true],[inert],template,noscript").remove()
                    return e.text().trim()
                }
                val expected=liveOffers.mapNotNull { offer ->
                    val current=visible(offer.selectFirst(".price-card__price > .price-card__final"))
                    if(current.isBlank()) null else BookPrice(visible(offer.selectFirst(".price-card__label")),current,
                        visible(offer.selectFirst(".price-card__price > .price-card__original")),
                        visible(offer.selectFirst("p.price-card__save")),
                        visible(offer.selectFirst("div.enroll > p.enroll__note")))
                }
                if(liveOffers.isNotEmpty()) {
                    check(expected.isNotEmpty() && detail.prices==expected)
                    if(expected.any { it.savings.isNotBlank() }) observedSections.add("advertised savings")
                    if(expected.any { it.accessNote.isNotBlank() }) observedSections.add("format note")
                }
                val advertisedNotes=liveCards.flatMap { card->
                    card.select("ul.book-trust > li").map { visible(it) }.filter(String::isNotBlank)
                }
                check(detail.offerNotices.flatMap { it.lines }==advertisedNotes)
                val info=doc.selectFirst("main .book-layout .book-top__info")
                check(detail.subtitle==info?.selectFirst(".book-top__subtitle")?.text().orEmpty())
                val body=doc.selectFirst("main .book-layout .book-layout__body")
                // Compare with separately scoped DOM selectors, not constant titles or prices.
                val about=body?.selectFirst("section[aria-labelledby=about-heading] > p.book-section__text")?.text()
                if(!about.isNullOrBlank()) {
                    check(detail.sections.first { it.id=="about-heading" }.lines.first()==about)
                    observedSections.add("about")
                }
                val specs=body?.select("section[aria-labelledby=specs-heading] > dl.book-specs > div").orEmpty()
                    .mapNotNull { row ->
                        val label=row.selectFirst("dt")?.text()
                        val value=row.selectFirst("dd")?.text()
                        if(label.isNullOrBlank() || value.isNullOrBlank()) null else BookFact(label,value)
                    }
                if(specs.isNotEmpty()) {
                    check(detail.sections.first { it.id=="specs-heading" }.facts==specs)
                    observedSections.add("specs")
                }
                val liveShelf=doc.select("main > section.more-books[aria-labelledby=more-books-heading]").singleOrNull()
                val sourceLinks=liveShelf?.select("div.container > ul.more-books__shelf > li.more-books__item > a.more-books__link").orEmpty()
                    .mapNotNull { link ->
                        val to=PublicBookRoutes.detail(link.attr("href"))
                        val name=link.selectFirst(".more-books__name")?.text().orEmpty()
                        if(to==null || to==book.url || name.isEmpty()) null else to to name
                    }.distinctBy { it.first }
                check(detail.related?.books.orEmpty().map { it.url to it.title }==sourceLinks)
                if(sourceLinks.isNotEmpty()) {
                    check(detail.related?.heading==liveShelf?.selectFirst("h2#more-books-heading")?.text())
                    if(relatedDestination==null) relatedDestination=sourceLinks.firstOrNull { (url,_) -> books.any { it.url==url } }
                }
                check(detail.url==book.url && detail.title.isNotBlank() && detail.formats.isNotEmpty())
                check(detail.prices.any { it.price.isNotBlank() })
                // The list and detail can legitimately advertise different format-specific prices.
                // Neither is an entitlement check or a transaction quote.
            }
        }

        phase("published related book destination") {
            val (url,title)=checkNotNull(relatedDestination)
            val target=PublicBooks.detail(url,PublicBooks.fetch(url))
            check(target.url==url && target.title==title)
        }

        phase("published book detail sections") { check(observedSections.containsAll(setOf("about","specs","advertised savings","format note"))) }

        phase("public practice setup") {
            val setup=PublicServices.practice(PublicServices.fetch(Site.QUIZ))
            check(setup.difficulties.size==4 && setup.lengths.size==3 && setup.warning.isNotBlank())
            check(setup.difficulties.count { it.defaultSelected }==1 && setup.lengths.count { it.defaultSelected }==1)
        }

        listOf("privacy policy" to Site.POLICY,"terms" to Site.TERMS,"refund policy" to Site.REFUND).forEach { (label,url) ->
            phase(label) {
                val policy=PublicServices.policy(url,PublicServices.fetch(url))
                check(policy.url==url && policy.title.isNotBlank() && policy.sections.isNotEmpty())
                check(policy.sections.all { it.title.isNotBlank() && it.lines.isNotEmpty() })
            }
        }

        listOf("workshops" to Site.WORKSHOPS,"gift offers" to Site.GIFT,
            "scholarship give" to Site.SCHOLARSHIP,"scholarship receive" to Site.SCHOLARSHIP_APPLY).forEach { (label,url) ->
            phase(label) {
                val result=PublicDiscovery.parse(url,PublicDiscovery.fetch(url))
                check(result.route==url && result.title.isNotBlank())
                // Production parser recognizes the currently published explicit workshop empty state;
                // an unfamiliar populated layout must still fail closed.
                if(url==Site.WORKSHOPS) check(result.notices.isNotEmpty() || result.cards.isNotEmpty())
                else check(result.cards.isNotEmpty() && result.cards.all { it.title.isNotBlank() && it.price.isNotBlank() })
            }
        }
        assertTrue("Public guest transport failed: "+failures.joinToString("; "),failures.isEmpty())
    }
}
