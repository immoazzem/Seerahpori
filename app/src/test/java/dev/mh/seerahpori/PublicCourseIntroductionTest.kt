package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicCourseIntroductionTest {
    private val course=courses.last().url
    private val source="https://iframe.mediadelivery.net/embed/123/11111111-1111-4111-8111-111111111111"
    private fun frame(src:String=source,title:String="Example",extra:String="")=
        """<iframe title="$title" src="$src" $extra></iframe>"""
    private fun media(contents:String)= """<div class="course-media course-media--video">$contents</div>"""
    private fun page(body:String=media(frame()),url:String=course,where:String=url)=PublicCourseDetails.parse(url,Jsoup.parse("""
        <link rel="canonical" href="$url"><main><div class="container course-layout"><div class="course-main">
        $body<header class="course-head"><h1 class="course-head__title">Example</h1></header>
        </div></div></main>""",where))
    @Test fun readsOnlyPublicOverviewWithoutAPlaybackGrantOrLesson() {
        val detail=page(media(frame(source+"?autoplay=false&amp;responsive=true")))
        val intro=checkNotNull(detail.introduction)
        assertEquals(course,intro.course);assertNull(detail.primaryFreePreview)
        assertNotNull(intro.revalidated(page()))
        assertNull(intro.revalidated(page(media(frame(source.replace("/123/","/456/"))))))
        assertNull(intro.revalidated(page(media(frame()),courses.first().url)))
        assertEquals("PublicCourseIntroduction(redacted)",intro.toString())
    }
    @Test fun hiddenAmbiguousOrUnrelatedMarkupCannotLaunchPlayer() {
        for(body in listOf(
            media(frame(title="Some other course")),media(frame()+frame()),media(frame())+media(frame()),
            "<section>"+media(frame())+"</section>", media("<div>"+frame()+"</div>"),
            media(frame(extra="hidden")),media(frame(extra="srcdoc='x'")),media(frame(extra="data-src='x'")),
            media(frame()).replace("class=", "inert class="),media(frame()+"<video></video>"),
            media(frame(source.replace("iframe.mediadelivery.net","unrelated.example"))),
            media(frame(source+"#unverified")),media(frame(source+"?token=testonly&expires=12345")),
            media(frame(source+"?muted=yes")),media(frame(source+"?preload=true&preload=true")),
            media(frame(source+"?unlisted=1")),media(frame(source.replace("https:","http:")))
        )) assertNull(page(body).introduction)
        assertNull(page(where=courses.first().url).introduction)
        assertNull(page(url=PublicCampaign.BUNDLE).introduction)
    }
}
