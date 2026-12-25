package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicCoursePrimaryPreviewTest {
    private val course=courses.last()
    private val url=course.url
    private val first=course.preview(course.samples.first())
    private val other=course.preview(course.samples[1])
    private fun badge(dest:String=first,attrs:String="")=
        """<a class="enrolled-count__free" $attrs href="$dest">৫টি ফ্রি ক্লাস দেখুন</a>"""
    private fun card(dest:String=first,attrs:String="")=
        """<a class="free-demo" $attrs href="$dest"><span class="free-demo__icon" aria-hidden="true"></span><span class="free-demo__text"><strong>ফ্রি ডেমো ক্লাস দেখুন</strong><small>৫টি ক্লাস একদম ফ্রি</small></span></a>"""
    private fun row(dest:String=first,cls:String="is-free",attrs:String="")=
        """<li class="curriculum__lesson $cls" $attrs><span class="curriculum__lesson-title">Public lesson</span><a class="curriculum__watch" href="$dest">ফ্রি দেখুন</a></li>"""
    private fun document(header:String,aside:String,rows:String)="""<main><div class="container course-layout">
        <div class="course-main"><p class="enrolled-count">$header</p><header class="course-head"><h1 class="course-head__title">Published course</h1></header>
        <section class="course-block"><details class="curriculum__module"><summary><span class="curriculum__title">Module</span></summary>
        <ol>$rows</ol></details></section></div>
        <aside class="course-aside"><div class="price-card">$aside</div></aside></div></main>"""
    private fun read(header:String=badge(),aside:String=card(),rows:String=row(),source:String=url):String? =
        PublicCourseDetails.parse(source,Jsoup.parse(document(header,aside,rows))).primaryFreePreview

    @Test fun usesTheAdvertisedTargetNotFirstCurriculumRowAndAcceptsOneUnambiguousPlacement() {
        assertEquals(first,read(badge(first.removePrefix(Site.ROOT)),card(),row(other)+row()))
        assertEquals(other,read("",card(other),row()+row(other)))
        assertEquals(first,read(badge(),"",row()))
        assertNull(read("","",row()))
    }
    @Test fun rejectsConflictingDuplicateHiddenAndForeignAdvertisements() {
        assertNull(read(badge(),card(other),row()+row(other)))
        assertNull(read(badge()+badge(),card()))
        assertNull(read("",card()+card(),row()))
        assertNull(read(badge(first,"hidden"),"",row()))
        assertNull(read("",card(first,"aria-disabled='true'"),row()))
        assertNull(read("<div hidden>"+badge()+"</div>","",row()))
        val foreign=courses.first().preview(courses.first().samples.first())
        for(dest in listOf(foreign,"/learn/private/lesson",url+"/checkout",first+"?key=unexpected","https://example.org/preview/x")) {
            assertNull(read(badge(dest),card(dest),row(dest)))
        }
        assertNull(read(source=PublicCampaign.BUNDLE))
    }
    @Test fun requiresMatchingVisibleFreeCurriculumEvidenceAndRecognizableAction() {
        assertNull(read(rows=row(other)));assertNull(read(rows=row(cls="not-free")));assertNull(read(rows=row(attrs="inert")))
        assertNull(read(rows=row()+row()));assertNull(read(rows=row().replace("curriculum__watch","different")))
        assertNull(read(rows=row().replace("<a class=", "<a style='display:none' class=")))
        assertNull(read(header=badge().replace("ফ্রি ক্লাস দেখুন","ভর্তি করুন"),aside=""))
        assertNull(read(header="",aside=card().replace("ফ্রি ডেমো ক্লাস দেখুন","ভর্তি করুন")))
        assertNull(read(header=badge().replace("৫টি","০টি"),aside=""))
        assertNull(read(header="",aside=card().replace("ক্লাস দেখুন","ক্লাস দেখুন না")))
        assertNull(read(header="",aside=card().replace("free-demo__text\"","free-demo__text\" style='visibility:hidden'")))
        assertNull(read(header="",aside="<div class='not-price-card-action'>"+card()+"</div>"))
    }
}
