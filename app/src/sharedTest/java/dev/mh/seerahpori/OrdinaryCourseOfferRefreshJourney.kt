package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import org.jsoup.Jsoup
import org.junit.Assert.*

internal fun ComposeContentTestRule.checkOrdinaryOfferRefresh() {
    val url=Site.CATALOG+"/sample"
    val state=AtomicReference("listed")
    val tick=AtomicLong(0)
    val reads=AtomicInteger(0)
    var opened=false
    fun source():PublicCourseDetail {
        reads.incrementAndGet()
        val mode=state.get()
        val end=if(mode=="expired") "2000-01-01T00:00:00Z" else "2099-01-01T15:24:00Z"
        val timer=if(mode=="withdrawn") "" else """<div class="offer-timer offer-timer--card"><p class="offer-timer__head"><span class="offer-timer__label">স্পেশাল অফার</span><span class="offer-timer__ends">অফার শেষ হতে বাকি</span></p><time class="offer-timer__units" datetime="$end">12:34</time></div>"""
        val inline=if(mode=="withdrawn" || mode=="moved-card") "" else """<p class="offer-timer offer-timer--inline"><span class="offer-timer__inline-label">অফার শেষ হতে বাকি</span><time class="offer-timer__inline-time" datetime="${if(mode=="conflict" || mode=="moved-bar") "2099-01-02T15:24:00Z" else end}">12:34</time></p>"""
        val price=if(mode=="withdrawn") "৳নতুন" else "৳৫০"
        val parsed=PublicCourseDetails.parse(url,Jsoup.parse("""<head><link rel="canonical" href="/courses/sample"></head>
            <body><div class="page page--with-bar"><main><div class="container course-layout"><div class="course-main"><header class="course-head"><h1 class="course-head__title">Sample course</h1></header></div>
            <aside class="course-aside"><div class="price-card">$timer<div class="price-card__price"><strong class="price-card__final">$price</strong></div></div></aside>
            </div></main><div class="enroll-bar"><div class="enroll-bar__inner"><div class="enroll-bar__info"><div class="enroll-bar__pricing">$inline</div></div></div></div></div></body>""",url).also { page ->
            if(mode=="moved-card") page.select("aside.course-aside > .price-card").single().wrap("<section></section>")
            if(mode=="moved-bar") page.select(".enroll-bar").single().wrap("<section></section>")
        })
        return if(mode!="near") parsed else parsed.copy(offerWindow=PublicCourseOfferWindow(parsed.offerWindow!!.end,
            CourseFeeClock.capture(Instant.parse("2099-01-01T15:23:58Z"),null,null,tick::get)))
    }
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{opened=true},{},{_,_->},{},
            loadPublicCourseList={PublicCourseIndex(listOf(PublicCourse(url,"Sample course","","৳৮০","","",false,"")),emptyList())},
            loadPublicCourseDetail={ require(it==url);source() })
    } }
    fun tag(s:String)=onNodeWithTag(s)
    fun wait(s:String)=waitUntil(18000){onAllNodesWithTag(s).fetchSemanticsNodes().isNotEmpty()}
    fun card(){wait("public-course-detail");tag("public-course-detail").performScrollToNode(hasText("Published price"))}
    fun refresh(next:String){state.set(next);onNodeWithContentDescription("Refresh").performClick();card()}
    tag("home-list").performScrollToNode(hasText("All courses"));onNodeWithText("All courses").performClick()
    wait("public-course-search");tag("public-course-search").performTextInput("Sample")
    tag("public-course-list").performScrollToNode(hasText("View details"));onNodeWithText("View details").performClick();card()
    tag("course-offer-deadline").assertTextContains("01 Jan 2099, 21:24",substring=true);tag("course-offer-left").assertExists()
    refresh("near");tag("course-offer-left").assertExists();onNodeWithText("৳৫০").assertExists()
    val checkedAt=reads.get();tick.set(2_000_000_000L)
    wait("course-offer-expired");tag("course-offer-left").assertDoesNotExist();onNodeWithText("৳৫০").assertDoesNotExist()
    runOnIdle {assertEquals("No refetch required at expiry",checkedAt,reads.get())}
    refresh("expired");tag("course-offer-expired").assertExists();tag("course-offer-left").assertDoesNotExist();onNodeWithText("৳৫০").assertDoesNotExist()
    refresh("conflict");tag("course-offer-unverified").assertExists();tag("course-offer-deadline").assertDoesNotExist();onNodeWithText("৳৫০").assertDoesNotExist()
    for(mode in listOf("moved-card","moved-bar")) {
        refresh(mode);tag("course-offer-unverified").assertExists();tag("course-offer-left").assertDoesNotExist()
        onNodeWithText("৳৫০").assertDoesNotExist()
    }
    refresh("withdrawn");tag("course-offer-deadline").assertDoesNotExist();tag("course-offer-unverified").assertDoesNotExist();onNodeWithText("৳নতুন").assertExists()
    onNodeWithContentDescription("Back").performClick();wait("public-course-search");tag("public-course-search").assertTextContains("Sample")
    runOnIdle { assertFalse(opened) }
}
