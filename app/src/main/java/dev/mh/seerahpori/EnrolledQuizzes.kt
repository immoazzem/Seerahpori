package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.text.Normalizer

/** Account-scoped, transient display metadata. Never fetch a lesson, ranking or quiz from this reader. */
internal sealed interface EnrolledQuizPage
internal data object UnknownQuizPage : EnrolledQuizPage
internal data class QuizOverview(val summary:String,val groups:List<QuizGroup>):EnrolledQuizPage
data class QuizNext(val label:String,val title:String)

internal object EnrolledQuizzes {
    private val board=Regex("/dashboard/leaderboard[?]course=([A-Za-z0-9_-]{1,96})")
    private val lesson=Regex("/learn/([A-Za-z0-9_-]{1,96})/[A-Fa-f0-9]{8}(?:-[A-Fa-f0-9]{4}){3}-[A-Fa-f0-9]{12}")
    private val statLabels=listOf("কুইজ দেওয়া","গড় স্কোর","এই মাসে অবস্থান","সর্বকালে অবস্থান")
    private const val hidden="[hidden],[inert],[aria-hidden=true],template"
    private fun normal(s:String)=Normalizer.normalize(s.trim(),Normalizer.Form.NFC)
    private fun visible(e:Element)=e.closest(hidden)==null
    private fun one(parent:Element,selector:String):Element=checkNotNull(parent.select(selector).singleOrNull()) {
        "Unrecognized quiz page"
    }.also { check(visible(it)) }
    private fun label(e:Element,max:Int=240):String=e.text().trim().also {
        check(visible(e) && e.select(hidden).isEmpty() && it.isNotBlank() && it.length<=max)
    }
    private fun link(node:Element,slug:String):String {
        val raw=node.attr("href")
        check(lesson.matchEntire(raw)?.groupValues?.get(1)==slug)
        return Site.ROOT+raw // No query stripping, traversal, fallback URL or network access.
    }
    private fun group(section:Element):QuizGroup {
        val header=one(section,"> header.mq-head")
        val top=one(header,"> div.mq-head__top")
        val title=label(one(top,"h2.mq-head__title"))
        val ranking=one(top,"a.mq-head__lb[href]")
        check(normal(label(ranking))==normal("লিডারবোর্ড"))
        val rankHref=ranking.attr("href")
        val slug=checkNotNull(board.matchEntire(rankHref)?.groupValues?.get(1))
        val progress=one(header,"p.mq-progress__text")
        label(one(progress,"> b"),80)
        val progressText=label(progress)
        val stats=one(header,"dl.mq-stats").children().map { div ->
            check(div.tagName()=="div" && div.children().map { it.tagName() }==listOf("dt","dd"))
            label(div.child(0),60) to label(div.child(1),80)
        }
        check(stats.map { normal(it.first) }==statLabels.map(::normal))
        val next=one(section,"> a.mq-next[href]")
        val nextUrl=link(next,slug)
        val text=one(next,"> span.mq-next__text")
        val nextLabel=label(one(text,"> small"))
        check(nextLabel.substringBefore('·').trim()=="পরবর্তী কুইজ" && '·' in nextLabel && nextLabel.substringAfter('·').isNotBlank())
        check(label(one(next,"> span.mq-next__cta"))=="শুরু করুন →")
        val nextTitle=label(one(text,"> b"))
        val list=one(section,"> ul.mq-list")
        val entries=list.children().map { li ->
            check(li.tagName()=="li" && li.childrenSize()==1)
            val item=one(li,"> a.mq-item[href]")
            val status=one(item,"> span.mq-item__start")
            check(label(status)=="কুইজ দিন" && item.select(".mq-item__score,.mq-item__result").isEmpty())
            QuizRow(label(one(item,"> span.mq-item__body > span.mq-item__title")),
                label(one(item,"> span.mq-item__no"),80),link(item,slug),label(status))
        }
        check(entries.isNotEmpty() && entries.distinctBy { it.url }.size==entries.size && entries.any { it.url==nextUrl })
        check(section.select("a").size==entries.size+2) // Only the next link, listed lessons and one leaderboard.
        return QuizGroup(title,stats,entries,Site.ROOT+rankHref,progressText,QuizNext(nextLabel,nextTitle))
    }
    fun parse(doc:Document):QuizOverview {
        if(doc.selectFirst("#login-page-title-contact,#login-page-title")!=null) throw SignInNeeded()
        val main=one(doc,"main.dash")
        check(main.select("form,button,input,select,textarea,[role=button]").isEmpty())
        val head=one(main,"> header.my-courses__head")
        check(label(one(head,"> div > h1.my-courses__title"))=="কুইজ")
        val subtitle=label(one(head,"> div > p.my-courses__subtitle"),1000)
        val sections=main.children().filter { it.tagName()=="section" && it.hasClass("mq") }
        check(sections.isNotEmpty() && main.childrenSize()==sections.size+1 && head.select("a").isEmpty())
        val groups=sections.map(::group)
        check(groups.map { it.ranks }.distinct().size==groups.size)
        return QuizOverview(subtitle,groups)
    }
    fun load(library:Library,current:()->Boolean,fetch:(String)->Document=Student::fetch):EnrolledQuizPage {
        if(!current() || library.status!=LibraryState.Ready) throw SignInNeeded()
        val allowed=library.courses.mapNotNull { row ->
            Student.lesson(row.resume)?.takeIf { it==row.resume }?.let(Student::slug)
        }.toSet()
        if(allowed.isEmpty()) return UnknownQuizPage // No confirmed enrolled course; not proof of "no quizzes".
        val doc=fetch(StudyRoutes.QUIZZES)
        if(!current()) throw SignInNeeded()
        val page=try { parse(doc) } catch (_:IllegalStateException) { return UnknownQuizPage }
        if(!current()) throw SignInNeeded()
        return if(page.groups.all { it.entries.all { row->Student.slug(row.url) in allowed } }) page else UnknownQuizPage
    }
}
