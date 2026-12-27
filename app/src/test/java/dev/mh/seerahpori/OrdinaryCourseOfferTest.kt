package dev.mh.seerahpori

import java.time.Instant
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class OrdinaryCourseOfferTest {
    private val path="/courses/sample"
    private val url=Site.ROOT+path
    private val iso="2031-09-14T08:07:06Z"
    private val time="<time class='offer-timer__units' datetime='$iso'>12:34</time>"
    private val marker="<p class='offer-timer__head'><span class='offer-timer__label'>স্পেশাল অফার</span><span class='offer-timer__ends'>অফার শেষ হতে বাকি</span></p>"
    private val timer="<div class='offer-timer offer-timer--card'>$marker$time</div>"
    private val price="<p class='price-card__price'><span class='price-card__final'>৳৫০</span><del class='price-card__original'>৳৮০</del></p>"
    private val sticky="<p class='offer-timer offer-timer--inline'><span class='offer-timer__inline-label'>অফার শেষ হতে বাকি</span><time class='offer-timer__inline-time' datetime='$iso'>12:34</time></p>"
    private fun doc(primary:String=timer,inline:String=sticky,fee:String=price,before:String="",outside:String="",canonical:String=path) = Jsoup.parse("""<head><link rel='canonical' href='$canonical'></head><body><div class='page page--with-bar'>
        <main><div class='container course-layout'><div class='course-main'><h1 class='course-head__title'>Example</h1>$before</div>
        <aside class='course-aside'><div class='price-card'>$primary$fee</div></aside></div></main>
        <div class='enroll-bar'><div class='enroll-bar__inner'><div class='enroll-bar__info'><div class='enroll-bar__pricing'>$inline</div></div></div></div>
        <footer>$outside</footer></div></body>""",url)
    private fun assertInvalid(primary:String=timer,inline:String=sticky,fee:String=price){
        val found=PublicCourseDetails.parse(url,doc(primary,inline,fee)).offerWindow
        assertNotNull("Malformed timing cannot be treated as an ordinary untimed price",found)
        assertNull(found!!.end)
    }
    @Test fun onlyCurrentCanonicalOrdinaryCardProvidesExactTime() {
        assertEquals(Instant.parse(iso),PublicCourseDetails.parse(url,doc()).offerWindow!!.end)
        assertEquals(Instant.parse(iso),PublicCourseDetails.parse(url,doc(inline="")).offerWindow!!.end)
        assertNull(PublicCourseDetails.parse(url,doc("","",outside=timer+sticky)).offerWindow)
        val bundle=Site.ROOT+"/bundles/sample"
        assertNull(PublicCourseDetails.parse(bundle,doc(canonical="/bundles/sample")).offerWindow)
        assertTrue(runCatching{PublicCourseDetails.parse(url,doc(canonical="/courses/another"))}.isFailure)
    }
    @Test fun contradictoryDuplicateOrUnboundTimersNeverActivateAPromotionalPrice() {
        assertInvalid(inline=sticky.replace(iso,"2031-09-14T09:07:06Z"))
        assertInvalid(primary=timer+timer)
        assertInvalid(primary=timer.replace(time,time+time))
        assertInvalid(inline=sticky+sticky)
        assertInvalid(primary="")
        assertInvalid(primary="<section>$time</section>",inline="")
        assertInvalid(primary=timer.replace(iso,"12:34"))
        assertInvalid(primary=timer.replace("অফার শেষ হতে বাকি","Starts later"))
        assertInvalid(fee=price+price)
        assertInvalid(fee=price.replace("৳৫০",""))
        assertInvalid(primary=timer.replace("<time ","<time hidden "))
        assertInvalid(primary=timer.replace("<time ","<time style='display: none' "))
        assertInvalid(primary=timer.replace("<time ","<time aria-hidden='true' "))
    }
    @Test fun timingMarkersInChangedCardOrStickyLayoutAreNotSilentlyDiscarded() {
        fun assertUnknown(d:org.jsoup.nodes.Document){
            val offer=PublicCourseDetails.parse(url,d).offerWindow
            assertNotNull("Selection still found a fee card with timing evidence",offer)
            assertNull("Cannot verify a changed offer layout",offer!!.end)
        }
        assertUnknown(doc(inline="").also {it.select(".price-card").single().wrap("<section></section>")})
        assertUnknown(doc(inline="").also {it.select("aside").single().removeClass("course-aside")})
        assertUnknown(doc(inline=sticky.replace(iso,"2034-01-01T00:00:00Z")).also {
            it.select(".enroll-bar").single().wrap("<section></section>")
        })
    }
    @Test fun unrelatedTimerCannotOverrideACourseAndHiddenDecorativeDigitsAreNormal(){
        val markup=timer.replace(">12:34</time>","><span class='offer-timer__unit' aria-hidden='true'>১২</span></time>")
        val decoy=timer.replace(iso,"2034-04-01T01:02:03Z")
        assertEquals(Instant.parse(iso),PublicCourseDetails.parse(url,doc(markup,before=decoy,outside=decoy)).offerWindow!!.end)
    }
    @Test fun responseTimeUsesTheLaterOfLocalTimeAndAgedServerDateThenOnlyElapsedTime(){
        val start=Instant.parse("2030-01-01T00:00:00Z")
        var ticks=57L
        val date="Tue, 1 Jan 2030 00:00:00 GMT"
        val early=CourseFeeClock.capture(start.minusSeconds(90),date,"10"){ticks}
        val window=PublicCourseOfferWindow(start.plusSeconds(12),early)
        assertEquals(start.plusSeconds(10),window.now());assertEquals(CourseOfferState.LISTED,window.state(window.now()))
        ticks+=1_999_000_000L
        assertEquals(CourseOfferState.LISTED,window.state(window.now()))
        ticks+=1_000_000L
        assertEquals(CourseOfferState.EXPIRED,window.state(window.now()))
        ticks+=8*60*60*1_000_000_000L
        assertEquals(CourseOfferState.EXPIRED,window.state(window.now()))
        val late=CourseFeeClock.capture(start.plusSeconds(70),date,"10"){ticks}
        assertEquals(start.plusSeconds(70),late.now())
        val invalid=CourseFeeClock.capture(start,null,"n/a"){ticks}
        assertEquals(start,invalid.now())
    }
}
