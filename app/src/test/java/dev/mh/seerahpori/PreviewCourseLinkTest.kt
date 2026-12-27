package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PreviewCourseLinkTest {
    private val parent=courses.first()
    private val here=parent.preview(parent.samples[1])
    private val url=parent.url
    private val title="Actual catalog title"
    private val label="কোর্সের বিস্তারিত দেখুন"
    private val link="<a href='"+url.removePrefix(Site.ROOT)+"'>"+label+"</a>"
    private val origin=PreviewCourseLink(here,url)
    private val card=PublicCourse(url,title,"","","","",false,"")
    private val row=PublicLesson("Current free sample","2",true,here)
    private val full=PublicCourseDetail(url,title,false,modules=listOf(PublicModule("Course module","",listOf(row))))
    private var reads=mutableListOf<String>()
    private fun read(html:String=link,at:String=here,items:List<PublicCourse> = listOf(card),
        detail:PublicCourseDetail=full,route:PreviewCourseLink=origin):PublicCourseDetail? {
        reads.clear()
        return route.read({ p->reads+="preview";assertEquals(here,p);Jsoup.parse(html,at) },
            { reads+="catalog";PublicCourseIndex(items,emptyList()) },
            {u->reads+="course";assertEquals(url,u);detail})
    }
    private fun body(s:String=link)="<main>"+s+"</main>"
    @Test fun enteringAlwaysChecksCurrentNamedLinkListingAndIndependentFreeClassMembership() {
        assertEquals(full,read(body()));assertEquals(listOf("preview","catalog","course"),reads)
        assertNull(read(body("<p>No details here</p>")));assertEquals(listOf("preview"),reads)
        assertEquals(full,read(body()));assertEquals(listOf("preview","catalog","course"),reads)
    }
    @Test fun aDifferentPrivateOrNonCanonicalStartNeverFetchesAnything() {
        val foreign=courses.last()
        for(route in listOf(PreviewCourseLink(here,foreign.url),PreviewCourseLink(url+"/unexpected",url),
            PreviewCourseLink(Site.ROOT+"/learn/private-course/example",url),PreviewCourseLink(here,url+"?x=1"))) {
            assertNull(read(body(),route=route));assertTrue(reads.isEmpty())
        }
    }
    @Test fun changedHiddenAmbiguousOrOffSiteSourceDoesNotFetchTheCatalogOrTheCourse() {
        for(html in listOf(body(link+link),body(link.replace(url.removePrefix(Site.ROOT),courses.last().url)),
            body("<section hidden>"+link+"</section>"),body(link.replace("<a ","<a download ")),
            body(link.replace(label,"Continue")),body(link.replace("<a ","<a onclick='x()' ")),
            "<head><base href='https://elsewhere.invalid/'></head>"+body(),body("<form>"+link+"</form>"))) {
            assertNull(read(html));assertEquals(listOf("preview"),reads)
        }
        assertNull(read(body(),at=courses.last().let { it.preview(it.samples.first()) }));assertEquals(listOf("preview"),reads)
    }
    @Test fun withdrawnDuplicateOrWrongKindListingNeverRequestsCourseDetails() {
        for(items in listOf(emptyList(),listOf(card,card),listOf(card.copy(bundle=true)),listOf(card.copy(url=courses.last().url)))) {
            assertNull(read(body(),items=items));assertEquals(listOf("preview","catalog"),reads)
        }
    }
    @Test fun contradictoryDetailIdentityOrMissingReclassifiedOrDuplicateFreeRowIsNotShown() {
        for(d in listOf(full.copy(title="Foreign title"),full.copy(bundle=true),full.copy(url=courses.last().url),
            full.copy(modules=emptyList()),full.copy(modules=listOf(PublicModule("Other","",listOf(row,row)))),
            full.copy(modules=listOf(PublicModule("Locked","",listOf(row.copy(free=false))))))) {
            assertNull(read(body(),detail=d));assertEquals(listOf("preview","catalog","course"),reads)
        }
    }
}
