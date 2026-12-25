package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicCoursePaymentNoticeParserTest {
    private val course=Site.CATALOG+"/ummul-muminin-11"
    private val copy="বিকাশ, নগদ, রকেট বা কার্ড দিয়ে নিরাপদে পেমেন্ট করুন।"
    private fun note(text:String=copy,attrs:String="")="""<p class="enroll__note" $attrs>$text</p>"""
    private fun card(inner:String,attrs:String="")="""<aside class="course-aside" $attrs><div class="price-card"><strong class="price-card__final">৳৮৭০</strong><div class="enroll">$inner</div></div></aside>"""
    private fun page(aside:String,other:String="",url:String=course,canonical:String="")=Jsoup.parse("""$canonical<main><div class="container course-layout"><div class="course-main"><header class="course-head"><h1 class="course-head__title">Course</h1></header>$other</div>$aside</div></main><footer>${note()}</footer>""",url)
    @Test fun sourceTextOnlyAndCurrentMethodsNotInferredFromOtherSurfaces(){
        for(published in listOf(copy,"নগদ বা কার্ড দিয়ে পেমেন্ট করুন।","কার্ড দিয়ে পেমেন্ট করুন।")){
            val parsed=PublicCourseDetails.parse(course,page(card(note(published)),"<details>${note()}</details>"))
            assertEquals(published,parsed.paymentNotice)
            assertEquals("৳৮৭০",parsed.price)
            assertFalse(parsed.hasPublishedCouponEntry)
        }
    }
    @Test fun missingHiddenInteractiveOrAmbiguousNoticeDoesNotAdvertisePayment(){
        val invalid=listOf("",card(""),card("<div>${note()}</div>"),card(note()+note()),card(note())+card(note()),
            card(note(attrs="hidden")),card(note(attrs="aria-hidden='true'")),card(note(),"inert"),
            card(note(attrs="style='display: none'")),card(note()).replace("course-aside","course-aside hidden"),
            card(note(attrs="style='opacity: 0 !important'")),card(note(),"aria-hidden='true'"),
            card(note("<a href='/checkout'>$copy</a>")),card(note(attrs="onclick='whoops()'")),card(note(attrs="tabindex='0'")),
            card(note("কুপন কোড আছে?")),card(note("কার্ড দিয়ে পেমেন্ট করা যাবে না।")),
            card(note("কার্ড দিয়ে পেমেন্ট করুন। অগ্রিম বুকিং নিশ্চিত।")),
            card(note()).replace("price-card__final","other-price"))
        for((index,aside) in invalid.withIndex()){
            assertNull("case $index",PublicCourseDetails.parse(course,page(aside,"<section class='faq'>${note()}</section>")).paymentNotice)
        }
    }
    @Test fun differentProductsAndConflictingSourcesCannotSupplyTheCourseNote(){
        val bundle=Site.ROOT+"/bundles/example"
        assertNull(PublicCourseDetails.parse(bundle,page(card(note()),url=bundle)).paymentNotice)
        assertNull(PublicCourseDetails.parse(course,page(card(note()),url=Site.CATALOG+"/different")).paymentNotice)
        val canon="<link rel='canonical' href='$course'>"
        assertNull(PublicCourseDetails.parse(course,page(card(note()),canonical=canon+canon)).paymentNotice)
        assertNull(PublicCourseDetails.parse(course,page("",other=card(note()))).paymentNotice)
    }
}
