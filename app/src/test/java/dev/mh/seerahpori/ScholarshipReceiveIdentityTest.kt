package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class ScholarshipReceiveIdentityTest {
    private fun row(anchor:String):DiscoveryCard {
        val doc=Jsoup.parse("""<main><section class="sch-hero"><h1 class="sch-hero__title">Scholarships</h1><p class="sch-hero__lead">Choose</p><a class="sch-tabs__tab is-active" href="/scholarship?tab=apply">Receive</a></section><section class="sch-products"><ul><li class="sch-card"><h3 class="gift-card__title">Example course</h3><p class="sch-seats">স্কলারশিপের জন্য আবেদন চলছে</p><p class="sch-card__price"><span class="sch-price-label">মূল্য</span><span>৳৮৭০</span><del>৳২,৫০০</del></p>$anchor</li></ul></section></main>""", Site.SCHOLARSHIP_APPLY)
        return PublicDiscovery.parse(Site.SCHOLARSHIP_APPLY,doc).cards.single()
    }
    private fun a(url:String)= """<a class="sch-card__cta" href="$url">আবেদন করুন</a>"""
    @Test fun receiveKeepsTheSelectedCoursesOwnFirstPartyApplicationGuide() {
        assertNotEquals("The Receive card discards its published application guide",row(""),row(a("/scholarship/apply/course/example")))
    }
    @Test fun giveUnknownForeignOrAmbiguousDestinationsDoNotBecomeApplicationGuides() {
        val original=row("")
        listOf("/scholarship/give/course/example","/scholarship/apply/book/example","/scholarship/apply/course/example?next=x","//example.org/scholarship/apply/course/example").forEach { assertEquals(original,row(a(it))) }
        assertEquals(original,row(a("/scholarship/apply/course/example")+a("/scholarship/apply/course/other")))
        assertEquals(original,row("<div hidden>"+a("/scholarship/apply/course/example")+"</div>"))
    }
}
