package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

internal object AccessGuideFixture {
    val url=Site.CATALOG+"/test-course"
    val path=url.removePrefix(Site.ROOT)
    const val title="Test course"
    val link="""<a class="enroll__btn" href="$path/checkout">এনরোল করুন</a>"""
    val html="""<main><div class="course-layout"><div class="course-main"><header class="course-head"><h1 class="course-head__title">$title</h1></header></div><aside class="course-aside"><div class="price-card"><div class="enroll">$link</div></div></aside></div></main>"""
    fun detail(source:String=html)=PublicCourseDetails.parse(url,Jsoup.parse(source,url))
    val prep="""<main class="checkout"><a class="checkout__back" href="$path">Back</a><h1 class="checkout__title">এনরোলমেন্ট সম্পন্ন করুন</h1>
        <div class="checkout__grid"><section class="checkout-card"><h2 class="checkout-card__title">আপনার তথ্য</h2><form class="checkout-form">
        <div class="checkout-field"><label class="checkout-field__label">আপনার নাম</label></div>
        <div class="checkout-field phone-field"><label class="checkout-field__label">মোবাইল নম্বর</label><p class="checkout-field__hint">${CourseEnrollmentGuide.phone}</p></div>
        <div class="checkout-field"><label class="checkout-field__label">ইমেইল</label><p class="checkout-field__hint checkout-field__hint--warn">${CourseEnrollmentGuide.abroad}</p></div>
        </form></section><aside class="checkout-summary"><div class="checkout-summary__course"><p class="checkout-summary__name">$title</p></div></aside></div></main>"""
    fun parse(s:String,location:String=url+"/checkout")=CourseEnrollmentGuide.confirmed(detail(),Jsoup.parse(s,location))
}

class CourseEnrollmentGuideParserTest {
    private val f=AccessGuideFixture
    @Test fun detailOnlyAdvertisesItsOwnVisibleCanonicalEnrollmentAction() {
        assertTrue(f.detail().advertisesAccessGuide)
        for(bad in listOf(f.html.replace(f.link,""),f.html.replace(f.link,f.link+f.link),f.html.replace("/checkout","/checkout?x=1"),
            f.html.replace("/checkout","/paid"),f.html.replace("class=\"enroll\"","hidden class=\"enroll\""),
            f.html.replace("class=\"enroll__btn\"","onclick=\"x()\" class=\"enroll__btn\""))) assertFalse(f.detail(bad).advertisesAccessGuide)
    }
    @Test fun bindsIdentityAndRefusesAHiddenOrChangedAccountInstruction() {
        assertTrue(f.parse(f.prep))
        for(bad in listOf(f.prep.replace("href=\""+f.path,"href=\"/courses/other"),f.prep.replace(f.title,"Other"),
            f.prep.replace("phone-field","phone-field\" hidden=\""),f.prep.replace("মোবাইল নম্বর","Other field"),
            f.prep.replace(CourseEnrollmentGuide.abroad,"Updated rules"),f.prep.replace(CourseEnrollmentGuide.phone,"<a>Different</a>"),
            f.prep.replace("class=\"checkout__grid\"","style=\"display: none\" class=\"checkout__grid\""))) assertFalse(f.parse(bad))
        assertFalse(f.parse(f.prep,f.url+"/checkout?offer=1"))
        assertFalse(CourseEnrollmentGuide.confirmed(f.detail().copy(bundle=true),Jsoup.parse(f.prep,f.url+"/checkout")))
    }
}
