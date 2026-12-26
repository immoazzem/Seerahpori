package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class CampaignCurriculumTest {
    private val course=courses.single { it.slug=="quran-shikhi" }
    private val first=course.preview(course.samples[0])
    private val second=course.preview(course.samples[1])
    private fun row(n:String,t:String,free:Boolean=false,url:String?=null)=PublicLesson(t,n,free,url)
    private val a=row("ক্লাস ২.৭","First",true)
    private val b=row("ক্লাস ৩.৩","Second",true)
    private val locked=row("ক্লাস ৩.২","Locked")
    private fun mod(vararg rows:PublicLesson)=PublicModule("Published module","",rows.toList())
    private fun official(vararg rows:PublicLesson)=PublicCourseDetail(course.url,"Ordinary course",false,modules=listOf(mod(*rows)))
    private val page=official(a.copy(preview=first),b.copy(preview=second),locked)
    private val advertised=listOf(mod(a,b,locked))
    private fun actions(m:List<PublicModule>,hero:String?=first,d:PublicCourseDetail?=page)=
        CampaignCurriculum.merge(m,hero,d).flatMap { it.lessons }.mapNotNull { it.preview }

    @Test fun onlyExactIndependentPublicRowMatchesCanAcquireAnAction() {
        assertEquals(listOf(first,second),actions(advertised))
        val foreign=courses.first().let { it.preview(it.samples.first()) }
        for(bad in listOf<PublicCourseDetail?>(null,page.copy(bundle=true),page.copy(url=courses.first().url),
            official(b.copy(preview=second),locked),official(a.copy(preview=first),a.copy(preview=first),b.copy(preview=second)))) {
            assertTrue(actions(advertised,d=bad).isEmpty())
        }
        assertTrue(actions(advertised,hero=foreign).isEmpty())
        for(changed in listOf(b.copy(title="A different lesson",preview=second),b.copy(number="ক্লাস ৩.২",preview=second),
            b.copy(preview=foreign),b.copy(preview=second,free=false),b.copy(preview=second+"?v=2"))) {
            assertEquals(listOf(first),actions(advertised,d=official(a.copy(preview=first),changed,locked)))
        }
        assertEquals(listOf(first),actions(advertised,d=official(a.copy(preview=first),b.copy(preview=second),locked.copy(preview=second,free=true))))
        assertEquals(listOf(first),actions(listOf(mod(a,b,b.copy(title="Ambiguous class number"),locked))))
        assertEquals(listOf(first),actions(advertised,d=official(a.copy(preview=first),b.copy(preview=second),b.copy(title="Ambiguous",preview=null))))
        assertEquals(listOf(first),actions(advertised,d=page.copy(modules=listOf(mod(a.copy(preview=first)),mod(b.copy(preview=second)).copy(title="Different module")))))
        assertEquals(listOf(first),actions(listOf(mod(a,b.copy(free=false,preview=second),locked))))
        assertTrue(actions(advertised,hero=null).isEmpty())
    }
    private fun lesson(n:String,t:String,attrs:String="")="""<li class="curriculum__lesson is-free" $attrs><span class="curriculum__lesson-body"><span class="curriculum__lesson-no">$n</span><span class="curriculum__lesson-title">$t</span></span></li>"""
    private fun block(rows:String)="""<section class="course-block curriculum-card" aria-labelledby="lp-curriculum"><h2 id="lp-curriculum" class="course-block__title">কোর্স কারিকুলাম</h2><div class="curriculum"><details class="curriculum__module"><summary class="curriculum__head"><span class="curriculum__info"><span class="curriculum__label">মডিউল ১</span><span class="curriculum__title">Published module</span></span></summary><ol class="curriculum__lessons">$rows</ol></details></div></section>"""
    private fun read(h:String)=CampaignCurriculum.read(Jsoup.parse("<main>$h</main>",PublicCampaign.URL).select("main").single())
    @Test fun onlyTheNamedVisibleCampaignCurriculumContributesRowsAndItCannotSupplyDestinationUrls(){
        val h=block(lesson(a.number,a.title)+lesson(b.number,"Second<span hidden>Hidden text</span>")+
            lesson("ক্লাস ৯.১","Invisible","style='display: none'"))
        assertEquals(listOf(mod(a,b)),read(h))
        assertTrue(read(h+h).isEmpty());assertTrue(read("<div inert>$h</div>").isEmpty())
        assertTrue(read(h.replace("id=\"lp-curriculum\"","id=\"other\"")).isEmpty())
        val deceptive=lesson(a.number,"First<a href='https://invalid.example/'>bad</a>")
        val parsed=read(block(deceptive)).flatMap { it.lessons }
        assertTrue(parsed.all { it.preview==null && !it.title.contains("bad") })
    }
    @Test fun exactClassNumbersMatchAcrossScriptsWithoutCatchingTheirLongerNeighbour(){
        val modules=listOf(mod(row("ক্লাস ৩.৩","Small"),row("ক্লাস ১৩.৩","Other"),row("ক্লাস ৩.৩০","Larger")))
        assertEquals(listOf("Small"),modules.searchPublicLessons("3.3").flatMap { it.lessons }.map { it.title })
        assertEquals(listOf("Other"),modules.searchPublicLessons("১৩.৩").flatMap { it.lessons }.map { it.title })
        assertEquals(3,modules.searchPublicLessons("Published module").single().lessons.size)
    }
}
