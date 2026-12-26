package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicPreviewOutlineVisibilityTest {
    @Test fun onlyPublishedModuleAndLessonRowsAndTheirVisibleTitlesAreListed(){
        val c=courses.first()
        fun row(name:String,attr:String="",target:String=c.preview(c.samples.first()))=
            """<li class="curriculum__lesson is-free" $attr><span class="curriculum__lesson-no">1.1</span><span class="curriculum__lesson-title">$name</span><a class="curriculum__watch" href="$target">Watch</a></li>"""
        fun module(name:String,body:String,attr:String="")=
            """<details class="curriculum__module" $attr><summary><span class="curriculum__title">$name</span></summary><ol>$body</ol></details>"""
        val h=module("Visible",row("Public <span hidden>old title</span>")+row("Withdrawn","hidden")+row("Disabled","aria-hidden=true"))+
            module("Hidden module",row("Unpublished"),"style='display: none'")
        val doc=Jsoup.parse("<main><header><h1 class='course-head__title'>Course</h1></header>"+h+"</main>",c.url)
        val m=PublicCourseDetails.parse(c.url,doc).modules
        assertEquals("A guest full outline must not disclose hidden modules",listOf("Visible"),m.map{it.title})
        assertEquals(listOf("Public"),m.single().lessons.map{it.title})
    }
}
