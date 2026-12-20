package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class LessonVideoTest {
    private val id="01234567-89ab-cdef-1234-123456789abc"
    private val url="https://iframe.mediadelivery.net/embed/23/"+id
    private fun frame(src:String)="<iframe src='"+src+"'></iframe>"

    @Test fun acceptsOnlySelectedLesson() {
        val html="<a class='learn-outline__lesson is-current' href='/learn/course-a/unit-1'></a>"+
            "<div class='learn-player'>"+frame(url+"?autoplay=false")+"</div>"
        val source=requireNotNull(LessonVideo.from(Jsoup.parse(html),fakeFirst))
        assertEquals(23L,source.library)
        assertEquals(id,source.id)
        assertNull(source.token)
        assertNull(LessonVideo.from(Jsoup.parse(html),fakeFirst+"b"))
        assertNull(LessonVideo.from(Jsoup.parse(html+"<div id='login-page-title'></div>"),fakeFirst))
        assertNull(LessonVideo.from(Jsoup.parse(html),Site.DASHBOARD))
    }

    @Test fun signedGrantIsKeptTogetherAndRedacted() {
        val auth="?token=abcdefgh%2Bz&expires=2000000000"
        val source=requireNotNull(LessonVideo.parse(url+auth))
        assertEquals("abcdefgh+z",source.token)
        assertEquals(2000000000L,source.expires)
        assertEquals("LessonVideo(redacted)",source.toString())
        listOf("?token=abcdefgh","?expires=2000000000",auth+"&token=bad",auth+"&expires=123",
            "?token=abcdefgh&expires=oops","?token=&expires=5").forEach { assertNull(LessonVideo.parse(url+it)) }
    }

    @Test fun rejectsUntrustedFramesAndDirectFiles() {
        listOf(url.replace("https","http"),url.replace(".net/",".net.example/"),url.replace(".net/",".net:8080/"),
            url.replace("iframe.","name@iframe."),url.replace("23/","0/"),url.replace(id,"lesson"),
            url+"/playlist.m3u8",url+".mp4").forEach { assertNull(LessonVideo.parse(it)) }
    }

    @Test fun noGuessingBetweenVideos() {
        val other=frame(url.replace("/23/","/24/"))
        assertNull(LessonVideo.from(Jsoup.parse(frame(url)+other),fakeFirst))
        val marked="<div class='learn-player'>"+frame(url)+"</div>"
        assertEquals(23L,LessonVideo.from(Jsoup.parse(marked+other),fakeFirst)?.library)
        assertNull(LessonVideo.from(Jsoup.parse("<div class='learn-player'>"+frame(url)+other+"</div>"),fakeFirst))
    }

    @Test fun samePageAllowsOnlyHarmlessChanges() {
        assertTrue(LessonVideo.samePage(fakeFirst+"/?lang=bn#t",fakeFirst))
        assertFalse(LessonVideo.samePage(fakeFirst+"-other",fakeFirst))
        assertFalse(LessonVideo.samePage(fakeFirst.replace(".com/",".com.example/"),fakeFirst))
        assertFalse(LessonVideo.samePage(null,fakeFirst))
        assertFalse(LessonVideo.samePage(Site.DASHBOARD,Site.DASHBOARD))
    }
}
