package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URI

/** All authenticated page requests use complete, narrowly defined first-party destinations. */
object StudyRoutes {
    const val SHELF = Site.ROOT + "/dashboard/books"
    const val PROFILE = Site.ROOT + "/dashboard/profile"
    const val QUIZZES = Site.ROOT + "/dashboard/quizzes"
    const val RANKS = Site.ROOT + "/dashboard/leaderboard"
    const val AFFILIATE = Site.ROOT + "/dashboard/affiliate"
    const val SCHOLARSHIP_REQUESTS = Site.ROOT + "/dashboard/scholarship"
    const val SESSIONS = Site.ROOT + "/dashboard/sessions"
    private val bookPattern = Regex("/dashboard/books/[a-zA-Z0-9_-]{1,128}")
    private val period = Regex("course=[a-zA-Z0-9_-]{1,96}(&period=(month|six|all))?")
    private fun canonical(raw: String): String? {
        val link = if (raw.startsWith('/') && !raw.startsWith("//")) Site.ROOT + raw else raw
        return link.takeIf { Site.trusted(it) && it.startsWith(Site.ROOT + "/") }
    }
    private val deniedBookParts=setOf("login","logout","claim","checkout","download","print","buy","payment","order","orders","register","account","settings","auth","callback","verify")
    fun book(raw:String):String? = canonical(raw)?.let {
        val u=runCatching { URI(it) }.getOrNull() ?: return@let null
        if(u.rawQuery==null && u.rawFragment==null && bookPattern.matches(u.rawPath) &&
            u.rawPath.substringAfterLast('/').lowercase() !in deniedBookParts) Site.ROOT+u.rawPath else null
    }
    fun ranking(raw: String): String? {
        val link = canonical(raw) ?: return null
        if(link == RANKS) return link
        return link.takeIf { it.startsWith(RANKS + "?") && period.matches(it.substringAfter('?')) }
    }
    fun allowed(url: String) = url == SHELF || url == PROFILE || url == QUIZZES ||
        url == AFFILIATE || url == SESSIONS || url == SCHOLARSHIP_REQUESTS ||
        book(url) == url || ranking(url) == url
}

data class StudyBook(val url:String, val title:String, val author:String, val via:String)
data class GroupLink(val title:String, val url:String)
data class ProfileField(val label:String, val value:String, val locked:Boolean)
data class Profile(val name:String, val joined:String, val fields:List<ProfileField>, val google:String)
data class QuizRow(val title:String, val number:String, val url:String, val status:String)
data class QuizGroup(val course:String, val stats:List<Pair<String,String>>, val entries:List<QuizRow>, val ranks:String?)
data class RankRow(val place:String, val name:String, val points:String, val detail:String)
data class Ranking(val title:String, val tabs:List<Pair<String,String>>, val rows:List<RankRow>, val own:String, val rule:String)

private fun Element.label(css:String) = selectFirst(css)?.text()?.trim()?.take(240).orEmpty()
private fun Element.href(css:String) = selectFirst(css)?.attr("href").orEmpty()

object StudyPages {
    fun books(doc:Document):List<StudyBook> = AccountBookPages.parse(doc).owned

    fun groups(doc:Document) = doc.select(".join-now__course").mapNotNull {
        val url=it.href("a.join-now__btn--wa")
        if(!Regex("https://chat[.]whatsapp[.]com/[a-zA-Z0-9_-]{5,96}").matches(url.substringBefore('?')))
            return@mapNotNull null
        GroupLink(it.label(".join-now__title"),url.substringBefore('?'))
    }.distinctBy { it.url }

    fun profile(doc:Document):Profile {
        val name=doc.label(".profile-hero__name")
        check(name.isNotBlank())
        val fields=doc.select(".profile-row").mapNotNull { row ->
            val key=row.selectFirst(".profile-row__label")?.ownText()?.trim()?.take(80).orEmpty()
            if(key.isBlank() || key=="নাম" || key.equals("Name",true)) return@mapNotNull null
            ProfileField(key,row.label(".profile-row__value"),row.hasClass("is-locked"))
        }
        return Profile(name,doc.label(".profile-hero__joined"),fields,doc.label(".profile-google__state"))
    }

    fun quizzes(doc:Document):List<QuizGroup> {
        val groups=doc.select("section.mq")
        check(groups.isNotEmpty() || doc.selectFirst(".mq-empty,.mq__empty")!=null)
        return groups.map { group ->
            val stats=group.select(".mq-stats dt").mapNotNull { term ->
                val value=term.nextElementSibling()?.takeIf { it.tagName()=="dd" } ?: return@mapNotNull null
                term.text().take(60) to value.text().take(80)
            }
            val entries=group.select("a.mq-item").mapNotNull { item ->
                val url=Student.lesson(item.attr("href")) ?: return@mapNotNull null
                val title=item.label(".mq-item__title").ifBlank { return@mapNotNull null }
                QuizRow(title,item.label(".mq-item__no"),url,item.label(".mq-item__score,.mq-item__result,.mq-item__start"))
            }.distinctBy { it.url }
            check(entries.isNotEmpty() || group.selectFirst(".mq-item")==null)
            QuizGroup(group.label(".mq-head__title"),stats,entries,StudyRoutes.ranking(group.href(".mq-head__lb")))
        }
    }

    fun ranking(doc:Document):Ranking {
        val tabs=doc.select("a.lb-tab").mapNotNull { tab ->
            StudyRoutes.ranking(tab.attr("href"))?.let { tab.text().take(48) to it }
        }
        check(tabs.isNotEmpty() || doc.selectFirst(".lb,.lb-empty")!=null)
        val podium=doc.select(".lb-podium__spot").mapNotNull { item ->
            val n=(1..3).find { item.hasClass("lb-podium__spot--"+it) } ?: return@mapNotNull null
            RankRow(n.toString(),item.label(".lb-podium__name"),item.label(".lb-podium__points"),item.label(".lb-podium__quizzes"))
        }.sortedBy { it.place }
        val rows=doc.select(".lb-row").map {
            RankRow(it.label(".lb-row__rank"),it.label(".lb-row__name"),it.label(".lb-row__points"),it.label(".lb-row__meta"))
        }
        val all=(podium+rows).filter { it.name.isNotBlank() }.distinctBy { it.place.western().filter(Char::isDigit) to it.name }
        return Ranking(doc.label(".lb-stage__title"),tabs,all,doc.label(".lb-unranked,.lb-me"),doc.label(".lb-rule"))
    }
}

/** These links come from the current learner's actual Read and Download controls. */
data class StudyDocument(val title:String, val view:String?, val download:String?, val print:Boolean=false)

object StudyDocuments {
    private val driveID=Regex("[A-Za-z0-9_-]{5,160}")
    private val driveView=Regex("/file/d/([a-zA-Z0-9_-]{5,160})/(view|preview)")
    private fun google(raw:String):URI? = runCatching { URI(raw) }.getOrNull()?.takeIf {
        it.scheme=="https" && it.port==-1 && it.userInfo==null && it.fragment==null
    }
    fun driveViewId(raw:String):String? {
        val u=google(raw) ?: return null
        if(u.host!="drive.google.com") return null
        return driveView.matchEntire(u.rawPath)?.groupValues?.get(1)
    }
    fun downloadId(raw:String):String? {
        val u=google(raw) ?: return null
        if(u.host!="drive.google.com" || u.rawPath!="/uc") return null
        val parts=u.rawQuery?.split('&') ?: return null
        if(parts.count { it.startsWith("export=") }!=1 || "export=download" !in parts) return null
        return parts.singleOrNull { it.startsWith("id=") }?.substringAfter('=')?.takeIf(driveID::matches)
    }
    fun downloadTarget(raw:String):Boolean {
        val uri=google(raw) ?: return false
        return when(uri.host) {
            "drive.google.com" -> downloadId(raw)!=null
            "drive.usercontent.google.com" -> uri.rawPath=="/download"
            else -> uri.host?.endsWith(".googleusercontent.com")==true
        }
    }
    private fun document(title:String,open:String,download:String,print:Boolean):StudyDocument? {
        val view=driveViewId(open)
        val id=downloadId(download)
        val paired=if(id!=null && (view==null || id==view)) download else null
        if(view==null && paired==null) return null
        return StudyDocument(title,open.takeIf { view!=null },paired,print && paired!=null)
    }
    fun resources(doc:Document):List<StudyDocument> = doc.select("li.learn-resource").mapNotNull { item ->
        document(item.label(".learn-resource__title").ifBlank { "PDF" },item.href("a.learn-resource__title"),
            item.href("a.learn-resource__download"),false)
    }.distinctBy { it.view ?: it.download }
    fun reader(doc:Document):StudyDocument {
        val title=doc.label(".reader__title")
        check(title.isNotBlank())
        val links=doc.select("a.reader__tool").map { it.attr("href") }
        // Never infer access from a frame or hidden document. Only explicit reader tool links.
        val view=links.firstOrNull { driveViewId(it)!=null }.orEmpty()
        val download=links.firstOrNull { downloadId(it)!=null }.orEmpty()
        val canPrint=doc.select(".reader__tool").any {
            val label=it.attr("aria-label")+" "+it.attr("title")+" "+it.text()
            label.contains("প্রিন্ট") || label.contains("print",true)
        }
        return checkNotNull(document(title,view,download,canPrint))
    }
}
