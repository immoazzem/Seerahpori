package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicPreviewOutlineAccessTest {
    private val c=courses.first()
    private val current=c.preview(c.samples[1])
    private val other=c.preview(c.samples.first())
    private val foreign=courses.last().let{it.preview(it.samples.first())}
    private val label="কোর্সের বিস্তারিত দেখুন"
    private fun link(target:String=c.url,attrs:String="")="""<a href="$target" $attrs>$label</a>"""
    private fun doc(html:String,at:String=current)=Jsoup.parse("<main>$html</main>",at)
    private fun row(number:String,name:String,preview:String?,free:Boolean=preview!=null)=PublicLesson(name,number,free,preview)
    private val a=row("ক্লাস ২.১","Current title",current)
    private val b=row("ক্লাস ১.১","Other free title",other)
    private val closed=row("ক্লাস ১১.১","Private-class title",null)
    private fun course(vararg rows:PublicLesson)=PublicCourseDetail(c.url,"Course",false,modules=listOf(PublicModule("Module A","",rows.toList())))

    @Test fun namedVisibleCourseLinkMustBelongToThisKnownPublicLesson() {
        assertEquals(c.url,PublicPreviewOutlines.source(current,doc(link(c.url.removePrefix(Site.ROOT)))))
        for(html in listOf(link(c.url+"?source=wrong"),link(courses.last().url),link(c.url+"/enroll"),link("//external.example/x"),
                link(attrs="hidden"),link(attrs="aria-disabled=true"),"<div style='display: none'>"+link()+"</div>",
                link()+link(),"<form>"+link()+"</form>",link().replace(label,"Other"))) {
            assertNull(PublicPreviewOutlines.source(current,doc(html)))
        }
        assertNull(PublicPreviewOutlines.source(current,doc(link(),foreign)))
        val private=Site.ROOT+"/learn/"+c.slug+"/example"
        assertNull(PublicPreviewOutlines.source(private,doc(link(),private)))
    }
    @Test fun onlyDistinctVisibleSameCoursePreviewsAreActionsAndSourceItselfMustStillBeListed(){
        val d=course(a,b,closed,row("3.3","Foreign",foreign),row("5.5","Not free",other,false))
        val outline=PublicPreviewOutlines.checked(current,c.url,d)!!
        assertTrue(outline.canOpen(other))
        assertFalse(outline.canOpen(current));assertFalse(outline.canOpen(foreign))
        assertNull(PublicPreviewOutlines.checked(current,c.url,course(b)))
        assertNull(PublicPreviewOutlines.checked(current,c.url,course(a,a,b)))
        assertNull(PublicPreviewOutlines.checked(current,c.url,d.copy(bundle=true)))
        assertNull(PublicPreviewOutlines.checked(current,courses.last().url,d))
        assertFalse(PublicPreviewOutlines.checked(current,c.url,course(a,b,b))!!.canOpen(other))
        assertFalse(PublicPreviewOutlines.checked(current,c.url,course(a,closed))!!.canOpen(other))
    }
    @Test fun BengaliAndEnglishClassNumbersAreExactAndModuleOrTitleSearchKeepsPublishedOrder() {
        val v=PublicPreviewOutlines.checked(current,c.url,course(a,b,closed))!!
        fun shown(q:String)=v.search(q).flatMap{it.lessons}.map{it.title}
        assertEquals(listOf(b.title),shown("১.১"))
        assertEquals(listOf(b.title),shown("1.1"))
        assertEquals(listOf(closed.title),shown("private-class"))
        assertEquals(listOf(a.title,b.title,closed.title),shown("module a"))
        assertTrue(shown("not a lesson").isEmpty())
    }
}
