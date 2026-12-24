package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** Transient view of visible provider labels. No cached identities, inferred scores or quiz attempts. */
internal object EnrolledRanking {
    private val periodRoute=Regex("/dashboard/leaderboard[?]course=([A-Za-z0-9_-]{1,96})&period=(month|six|all)")
    private const val hidden="[hidden],[inert],[aria-hidden=true],template"
    private fun Element.one(css:String)=checkNotNull(select(css).singleOrNull()).also { check(it.closest(hidden)==null) }
    private fun Element.shown(max:Int=240)=clone().let {
        check(closest(hidden)==null)
        it.select(hidden).remove()
        it.text().trim().also { v->check(v.isNotBlank() && v.length<=max) }
    }
    fun parse(doc:Document):Ranking {
        if(doc.selectFirst("#login-page-title-contact,#login-page-title")!=null) throw SignInNeeded()
        val main=doc.one("main.dash")
        val head=main.one("> header.my-courses__head")
        check(head.one("h1.my-courses__title").shown()=="লিডারবোর্ড")
        val summary=head.one("p.my-courses__subtitle").shown(1200)
        val lb=main.one("> div.lb")
        check(main.select("form,button,input,select,textarea,[role=button]").isEmpty())
        val stage=lb.one("> .lb-stage")
        val header=stage.one("> header.lb-stage__head")
        val title=header.one("h2.lb-stage__title").shown()
        val description=header.one("p.lb-stage__sub").shown(1200)
        val nav=header.one("nav.lb-tabs")
        val anchors=nav.children()
        val routes=anchors.map {
            check(it.tagName()=="a" && it.hasClass("lb-tab") && it.closest(hidden)==null)
            checkNotNull(periodRoute.matchEntire(it.attr("href")))
        }
        check(routes.map { it.groupValues[1] }.distinct().size==1)
        check(routes.map { it.groupValues[2] }.sorted()==listOf("all","month","six"))
        val tabs=anchors.map { it.shown(60) to (Site.ROOT+it.attr("href")) }
        val active=anchors.indices.singleOrNull { anchors[it].hasClass("is-active") } ?: error("Ambiguous leaderboard period")
        val podium=stage.one("> ol.lb-podium").children().map { spot->
            check(spot.tagName()=="li" && spot.hasClass("lb-podium__spot"))
            val n=(1..3).singleOrNull { spot.hasClass("lb-podium__spot--"+it) } ?: error("Unknown podium position")
            RankRow(n.toString(),spot.one(".lb-podium__name").shown(),spot.one(".lb-podium__points").shown(),spot.one(".lb-podium__quizzes").shown())
        }.sortedBy { it.place }
        check(podium.isNotEmpty() && podium.map { it.place }.distinct().size==podium.size)
        val own=lb.one("> .lb-unranked, > .lb-me")
        val quizLabel:String?
        val ownText:String
        if(own.hasClass("lb-unranked")) {
            ownText=own.one("> p").shown(1200)
            val quiz=own.one("> a[href]")
            check(quiz.attr("href")=="/dashboard/quizzes")
            quizLabel=quiz.shown(80)
        } else {
            // Preserve a provider-reported personal position as text only; never infer a ranked state.
            check(own.select("a").isEmpty())
            ownText=own.shown(1200)
            quizLabel=null
        }
        val list=lb.one("> section.lb-card")
        val listTitle=list.one("h3.lb-card__title").shown()
        val rest=list.one("ol.lb-list").children().map {
            check(it.tagName()=="li" && it.hasClass("lb-row"))
            RankRow(it.one(".lb-row__rank").shown(32),it.one(".lb-row__name").shown(),it.one(".lb-row__points").shown(),it.one(".lb-row__meta").shown())
        }
        // Do not silently ignore a new course selector or unrecognized navigation/action.
        check(main.select("a").size==tabs.size+(if(quizLabel!=null) 1 else 0))
        check(main.childrenSize()==2)
        return Ranking(title,summary,description,tabs,active,podium,listTitle,rest,ownText,quizLabel,lb.one("> p.lb-rule").shown(1600))
    }

    fun load(url:String,library:Library,current:()->Boolean,fetch:(String)->Document):Ranking? {
        if(!current() || library.status!=LibraryState.Ready) throw SignInNeeded()
        val allowed=library.courses.mapNotNull { Student.lesson(it.resume)?.takeIf { link->link==it.resume }?.let(Student::slug) }.toSet()
        if(allowed.isEmpty() || StudyRoutes.ranking(url)!=url) return null
        val requestedCourse=url.substringAfter("?course=","").substringBefore('&')
        if(requestedCourse.isNotEmpty() && requestedCourse !in allowed) return null
        val doc=fetch(url)
        if(!current()) throw SignInNeeded()
        val ranking=try { parse(doc) } catch (_:IllegalStateException) {return null}
        if(!current()) throw SignInNeeded()
        val active=ranking.tabs[ranking.active].second
        val course=active.substringAfter("?course=").substringBefore('&')
        return ranking.takeIf { course in allowed && (requestedCourse.isEmpty() || requestedCourse==course) &&
            ("&period=" !in url || active==url) }
    }
}
