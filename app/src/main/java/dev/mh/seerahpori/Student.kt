package dev.mh.seerahpori

import android.webkit.CookieManager
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URI
import javax.net.ssl.HttpsURLConnection

data class Enrollment(val name:String, private val lessonLinks:Set<String>, val next:String,
                      val done:Int, val total:Int, val lastStudy:String="") {
    constructor(name:String,resume:String,next:String,done:Int,total:Int,lastStudy:String=""):
        this(name,setOf(resume),next,done,total,lastStudy)

    // A course can be evidenced by two different lessons without either being the
    // confirmed Continue destination. Never turn a label or a guessed slug into membership.
    internal val courseSlug:String? = lessonLinks.map { link ->
        Student.lesson(link)?.takeIf { it==link }?.let(Student::slug)
    }.distinct().singleOrNull()
    val resume:String = lessonLinks.singleOrNull()?.takeIf { courseSlug!=null }.orEmpty()
    val hasKnownProgress:Boolean get()=total>0 && done in 0..total

    internal companion object {
        fun reconcile(slug:String,records:List<Enrollment>):Enrollment {
            // Unanimity over the *whole* group. A third copy cannot outvote a disagreement.
            val links=records.flatMapTo(linkedSetOf()) { it.lessonLinks }
            val progress=records.map { it.done to it.total }.distinct().singleOrNull() ?: (0 to 0)
            val title=records.map { it.name }.distinct().singleOrNull() ?: slug
            val next=if(links.size==1) records.map { it.next }.distinct().singleOrNull().orEmpty() else ""
            val last=records.map { it.lastStudy }.distinct().singleOrNull().orEmpty()
            return Enrollment(title,links,next,progress.first,progress.second,last)
        }
    }
}
data class Lesson(val link:String,val name:String,val number:String,val done:Boolean,val homework:Boolean=false)
data class Chapter(val title:String,val lessons:List<Lesson>)
data class Syllabus(val sections:List<Chapter>) {
    val all = sections.flatMap { it.lessons }
    fun at(link:String) = all.indexOfFirst { it.link == link }
    fun neighbor(link:String, delta:Int):Lesson? {
        val i=at(link)
        return if(i<0) null else all.getOrNull(i+delta)
    }
    fun search(query:String):List<Chapter> {
        val needle=query.trim().western()
        if(needle.isEmpty()) return sections
        return sections.mapNotNull { section ->
            if(section.title.western().contains(needle,true)) section else
                section.lessons.filter { (it.number+" "+it.name).western().contains(needle,true) }
                    .takeIf { it.isNotEmpty() }?.let { Chapter(section.title,it) }
        }
    }
}
fun String.western()=map { if(it in '০'..'৯') '0'+(it-'০') else it }.joinToString("")
enum class LibraryState { Checking, SignedOut, Ready, Unavailable }
data class Library(val status:LibraryState = LibraryState.Checking,val courses:List<Enrollment> = emptyList())
class SignInNeeded:Exception()

/** All student navigation metadata comes from same-origin HTML. No media URLs are extracted. */
object Student {
    const val MINE = Site.ROOT + "/dashboard/courses"
    const val LOGIN = Site.ROOT + "/login?next=%2Fdashboard%2Fcourses"
    private val lessonPath=Regex("/learn/[a-zA-Z0-9_-]{1,96}/[a-zA-Z0-9_-]{1,96}")
    fun lesson(raw:String?):String? {
        if(raw.isNullOrBlank() || raw.startsWith("//")) return null
        val url=if(raw.startsWith('/')) Site.ROOT+raw else raw
        if(!Site.trusted(url)) return null
        val path=URI(url).rawPath.trimEnd('/')
        return if(lessonPath.matches(path)) Site.ROOT+path else null
    }
    fun preview(link:String) = courses.firstOrNull { c -> c.samples.any { c.preview(it)==link } }
    fun slug(link:String)=link.removePrefix(Site.ROOT).split('/').getOrNull(2).orEmpty()
    fun isLibrary(url:String?) = Site.trusted(url) && URI(url!!).path.trimEnd('/') in listOf("/dashboard","/dashboard/courses")
    fun isMedia(link:String) = lesson(link)==link || preview(link)!=null
    private fun Element.label(selector:String)=selectFirst(selector)?.text()?.trim()?.take(180).orEmpty()
    fun enrollments(doc:Document):List<Enrollment> = enrollments(doc,allowEmpty=true)

    private fun Element.ownedEnrollmentNodes(selector:String):List<Element> = select(selector).filter {
        it.closest(".my-course")===this && visibleEnrollmentEvidence(it)
    }

    private fun Element.enrollmentLabel(selector:String):String = ownedEnrollmentNodes(selector).map { field ->
        // Preserve inline text order without including hidden text or nested related cards.
        val visible=field.clone()
        visible.select(".my-course").remove()
        visible.getAllElements().filterNot(::visibleEnrollmentEvidence).forEach { it.remove() }
        visible.text().trim().take(180)
    }.distinct().singleOrNull().orEmpty()

    private fun enrollments(doc:Document,allowEmpty:Boolean):List<Enrollment> {
        if(doc.selectFirst("#login-page-title-contact,#login-page-title")!=null) throw SignInNeeded()
        val cards=doc.select("article.my-course")
        val records=cards.filter { visibleEnrollmentEvidence(it) && it.parents().none { p -> p.hasClass("my-course") } }
            .mapNotNull row@{ item ->
                // Preserve CTA > title > media precedence. A wholly non-lesson tier can
                // fall through as before, but mixed visible actions do not establish a course.
                val links=listOf("a.my-course__cta",".my-course__title a","a.my-course__media")
                    .firstNotNullOfOrNull { selector ->
                        val seen=item.ownedEnrollmentNodes(selector).map { lesson(it.attr("href")) }
                        val lessons=seen.filterNotNull().toSet()
                        if(lessons.isNotEmpty() && seen.any { it==null }) return@row null
                        lessons.takeIf { it.isNotEmpty() }
                    } ?: return@row null
                val name=item.enrollmentLabel(".my-course__title").ifBlank { return@row null }
                val (done,total)=EnrollmentProgressEvidence.read(item) ?: (0 to 0)
                Enrollment(name,links,item.enrollmentLabel(".my-course__next").substringAfter(':').trim(),
                    done,total,item.enrollmentLabel(".my-course__meta").substringAfter(':').trim())
                    .takeIf { it.courseSlug!=null }
            }
        val enrolled=records.groupBy { checkNotNull(it.courseSlug) }.map { (slug,rows) -> Enrollment.reconcile(slug,rows) }
        check(enrolled.isNotEmpty() || (allowEmpty && cards.isEmpty() && EnrollmentEmptyEvidence.confirmed(doc))) {
            "Course list not confirmed"
        }
        return enrolled
    }
    fun outline(doc:Document,selected:String):Syllabus {
        require(lesson(selected)==selected)
        val seen=hashSetOf<String>()
        val modules=doc.select(".learn-outline__module").mapNotNull { node ->
            val rows=node.select("a.learn-outline__lesson[href]").mapNotNull row@{ a ->
                val link=lesson(a.attr("href")) ?: return@row null
                if(slug(link)!=slug(selected) || !seen.add(link)) return@row null
                val name=a.label(".learn-outline__name").ifBlank { return@row null }
                val num=Regex("[0-9০-৯]+(?:[.][0-9০-৯]+)?").find(a.label(".learn-outline__no"))?.value.orEmpty()
                Lesson(link,name,num,a.hasClass("is-done"),a.select(".learn-outline__tag").any { it.text().contains("হোম") || it.text().contains("homework",true) })
            }
            if(rows.isEmpty()) null else Chapter(node.label(".learn-outline__title")
                .ifBlank { node.label(".learn-outline__label") },rows)
        }
        return Syllabus(modules).also { check(it.at(selected)>=0) }
    }
    fun free(c:Course,english:Boolean)=Syllabus(listOf(Chapter(if(english) "Free lessons" else "ফ্রি ক্লাস",
        c.samples.map { s -> Lesson(c.preview(s),if(english) s.en else s.bn,if(english) s.number else s.number.bengaliDigits(),false) })))

    // Only fixed first-party HTTPS routes. Never forward the user's session through a redirect.
    fun fetch(url:String):Document {
        val publicPreview=preview(url)!=null
        require(url==MINE || url==Site.DASHBOARD || lesson(url)==url || publicPreview || StudyRoutes.allowed(url))
        val connection=URI(url).toURL().openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects=false
            connection.connectTimeout=12000
            connection.readTimeout=18000
            connection.useCaches=false
            connection.setRequestProperty("Accept","text/html")
            connection.setRequestProperty("Cache-Control","no-cache")
            if(!publicPreview) {
                val cookie=CookieManager.getInstance().getCookie(url)?.takeIf { it.isNotBlank() } ?: throw SignInNeeded()
                connection.setRequestProperty("Cookie",cookie)
            }
            val code=connection.responseCode
            if(code==401 || (code in 300..399 && Site.login(
                URI(url).resolve(connection.getHeaderField("Location") ?: "/").toString()))) throw SignInNeeded()
            check(code==200)
            val doc=connection.inputStream.use { Jsoup.parse(it,"UTF-8",url) }
            if(!publicPreview && doc.selectFirst("#login-page-title-contact,#login-page-title")!=null) throw SignInNeeded()
            return doc
        } finally { connection.disconnect() }
    }
    fun library(read:(String)->Document=::fetch):Library = try {
        val items=try { enrollments(read(MINE)) } catch(e:SignInNeeded) { throw e }
            catch(_:Exception) { enrollments(read(Site.DASHBOARD),allowEmpty=false) }
        Library(LibraryState.Ready,items)
    } catch(e:SignInNeeded) { Library(LibraryState.SignedOut) }
      catch(_:Exception) { Library(LibraryState.Unavailable) }
}
