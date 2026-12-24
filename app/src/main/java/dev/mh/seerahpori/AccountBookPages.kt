package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.text.Normalizer

data class AccountBookOffer(val url:String,val title:String,val subtitle:String,val price:String)
enum class AccountOfferState { Advertised, NotReported, Unrecognized }
data class AccountBookOffers(val state:AccountOfferState=AccountOfferState.NotReported,val items:List<AccountBookOffer> = emptyList())
enum class PrintedOrderState { ExplicitEmpty, NotReported, Unrecognized }
data class AccountBookShelf(val owned:List<StudyBook>,val free:AccountBookOffers=AccountBookOffers(),
    val printed:PrintedOrderState=PrintedOrderState.NotReported,val more:AccountBookOffers=AccountBookOffers())

/** Observed read-only sections of the first-party learner shelf. No claim form, order details,
 * private URLs outside the owned section, account identifiers or media are reproduced or retained. */
object AccountBookPages {
    private fun norm(value:String)=Normalizer.normalize(value.trim(),Normalizer.Form.NFC)
    private fun text(root:Element,selector:String,limit:Int=240)=root.selectFirst(selector)?.text()?.trim()?.take(limit).orEmpty()
    private fun Element.isHeading(name:String)=tagName()=="h2" && hasClass("my-books__heading") && norm(text())==norm(name)
    private fun owned(main:Element):List<StudyBook> {
        val heading=main.children().singleOrNull { it.isHeading("ই-বুক") } ?: error("Owned section not recognized")
        val node=heading.nextElementSibling() ?: error("Owned section missing")
        if(node.hasClass("my-books__none") || node.hasClass("shelf__empty")) {
            check(node.text().isNotBlank())
            check(node.select("a.shelf__read").isEmpty())
            return emptyList()
        }
        check(node.tagName()=="ul" && node.hasClass("shelf"))
        val rows=node.children().filter { it.tagName()=="li" && it.hasClass("shelf__item") }
        check(rows.isNotEmpty())
        val items=rows.mapNotNull { row ->
            val link=row.select("a.shelf__read[href]").singleOrNull()?.attr("href")
                ?.let(StudyRoutes::book) ?: return@mapNotNull null
            val title=text(row,".shelf__title").ifBlank { return@mapNotNull null }
            StudyBook(link,title,text(row,".shelf__course"),text(row,".shelf__via"))
        }
        check(items.isNotEmpty()) { "No recognized owned book controls" }
        val grouped=items.groupBy { it.url }
        check(grouped.values.all { it.distinct().size==1 }) { "Conflicting owned entries" }
        return items.distinctBy { it.url }
    }

    private fun offers(main:Element,free:Boolean):AccountBookOffers {
        val sectionClass=if(free) "free-shelf" else "locked"
        val sections=main.children().filter { it.tagName()=="section" && it.hasClass(sectionClass) }
        if(sections.isEmpty()) return AccountBookOffers()
        if(sections.size!=1) return AccountBookOffers(AccountOfferState.Unrecognized)
        val section=sections.single()
        return runCatching {
            val grid=section.select(if(free) "ul.free-shelf__grid" else "ul.locked__grid.locked__grid--book").singleOrNull()
                ?: error("Unrecognized offer layout")
            val cards=if(free) grid.select("li.free-book") else grid.select("a.locked__item[href]")
            check(cards.isNotEmpty())
            val rows=cards.map { card ->
                val link=if(free) card.select("a.free-book__title[href]").singleOrNull()?.attr("href") else card.attr("href")
                val url=PublicBookRoutes.detail(link) ?: error("Unrecognized offer link")
                val title=text(card,if(free) ".free-book__title" else ".locked__title")
                check(title.isNotBlank())
                AccountBookOffer(url,title,text(card,if(free) ".free-book__sub" else ".locked__sub"),
                    text(card,if(free) ".free-book__price" else ".locked__price",80))
            }
            check(rows.groupBy { it.url }.values.all { it.distinct().size==1 })
            AccountBookOffers(AccountOfferState.Advertised,rows.distinctBy { it.url })
        }.getOrElse { AccountBookOffers(AccountOfferState.Unrecognized) }
    }

    private fun printed(main:Element):PrintedOrderState {
        val headings=main.children().filter { it.isHeading("ছাপা বইয়ের অর্ডার") }
        if(headings.isEmpty()) return PrintedOrderState.NotReported
        if(headings.size!=1) return PrintedOrderState.Unrecognized
        val next=headings.single().nextElementSibling()
        return if(next?.tagName()=="p" && next.hasClass("my-books__none") &&
            next.text().isNotBlank() && next.select("a,form,button").isEmpty()) PrintedOrderState.ExplicitEmpty
            else PrintedOrderState.Unrecognized
    }

    fun parse(doc:Document):AccountBookShelf {
        if(doc.selectFirst("#login-page-title-contact,#login-page-title")!=null) throw SignInNeeded()
        val main=doc.select("main.dash").singleOrNull() ?: error("Learner shelf missing")
        val header=main.children().singleOrNull { it.tagName()=="header" && it.hasClass("my-courses__head") }
            ?: error("Learner shelf heading missing")
        check(norm(text(header,"h1"))==norm("আমার বই")) { "Learner shelf not recognized" }
        return AccountBookShelf(owned(main),offers(main,true),printed(main),offers(main,false))
    }

    fun load(url:String):AccountBookShelf {
        require(url==StudyRoutes.SHELF)
        return parse(Student.fetch(url))
    }
}

internal class BookAccessChanged:Exception()
internal class ReaderControlsUnverified:Exception()

/** The exact owned action must still be advertised by the current account.
 * Neither cached A metadata nor a public product detail can authorize a reader request. */
internal object AccountBookAccess {
    fun authorize(url:String,shown:AccountBookShelf,current:()->Boolean,
                  refresh:()->AccountBookShelf):StudyBook {
        if(!current()) throw SignInNeeded()
        if(StudyRoutes.book(url)!=url || shown.owned.none { it.url==url }) throw BookAccessChanged()
        val latest=refresh()
        if(!current()) throw SignInNeeded()
        return latest.owned.singleOrNull { it.url==url } ?: throw BookAccessChanged()
    }

    fun document(url:String,shown:AccountBookShelf,current:()->Boolean,
                 refresh:()->AccountBookShelf,reader:(String)->Document):StudyDocument {
        val owned=authorize(url,shown,current,refresh)
        if(!current()) throw SignInNeeded()
        val page=reader(owned.url)
        if(!current()) throw SignInNeeded()
        return try { StudyDocuments.reader(page) }
        catch(_:IllegalStateException) { throw ReaderControlsUnverified() }
    }
}
