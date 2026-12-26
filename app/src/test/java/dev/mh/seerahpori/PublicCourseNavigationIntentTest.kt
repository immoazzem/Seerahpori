package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicCourseNavigationIntentTest {
    @Test fun aPublicNumberAndKnownUrlAreNotEnoughForADownloadOrScriptedControl() {
        val course=courses.single { it.slug=="quran-shikhi" }
        val previewUrl=course.preview(course.samples.first())
        fun read(attrs:String):PublicLesson {
            val html="""<main><h1 class="course-head__title">Course</h1><details class="curriculum__module"><summary><span class="curriculum__title">Module</span></summary><ol>
                <li class="curriculum__lesson is-free"><span class="curriculum__lesson-no">2.7</span><span class="curriculum__lesson-title">Lesson</span>
                <a class="curriculum__watch" href="$previewUrl" $attrs>Watch</a></li></ol></details></main>"""
            return PublicCourseDetails.parse(course.url,Jsoup.parse(html,course.url)).modules.single().lessons.single()
        }
        assertEquals(previewUrl,read("").preview)
        for(attrs in listOf("download","onclick='return false'","aria-disabled='true'")) {
            val row=read(attrs)
            assertTrue(row.free)
            assertNull("A non-navigation watch control cannot corroborate a native classroom destination: "+attrs,row.preview)
        }
    }
}
