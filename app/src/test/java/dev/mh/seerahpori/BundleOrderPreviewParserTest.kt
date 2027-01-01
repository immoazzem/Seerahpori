package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

internal object BundleOrderFixture {
    val url=PublicCampaign.BUNDLE
    val path=url.removePrefix(Site.ROOT)
    const val title="Sample learning bundle"
    val action="""<a class="enroll__btn" href="$path/checkout">এনরোল করুন</a>"""
    val parent="""<main><div class="course-layout"><div class="course-main"><h1 class="course-head__title">$title</h1></div>
        <aside class="course-aside"><div class="price-card"><p><span class="price-card__final">৳৫০০</span><del class="price-card__original">৳<!-- -->৪,৫০০</del></p>
        <div class="enroll">$action</div></div></aside></div></main>"""
    val discount="""<div><dt>ছাড়<!-- --> (<!-- -->৮৯<!-- -->%)</dt><dd class="checkout-summary__discount">-৳<!-- -->৪,০০০</dd></div>"""
    val page="""<main class="checkout"><a class="checkout__back" href="$path">Back</a><h1 class="checkout__title">এনরোলমেন্ট সম্পন্ন করুন</h1>
        <div class="checkout__grid"><aside class="checkout-card checkout-summary"><h2 class="checkout-card__title">অর্ডার সারাংশ</h2>
        <div class="checkout-summary__course"><p class="checkout-summary__name">$title</p></div><dl class="checkout-summary__rows">
        <div><dt>বান্ডেলের মূল্য</dt><dd>৳৪,৫০০</dd></div>$discount<div class="checkout-summary__total"><dt>মোট পরিশোধ</dt><dd> <!-- -->৳৫০০</dd></div>
        </dl></aside></div></main>"""
    fun detail(s:String=parent)=PublicCourseDetails.parse(url,Jsoup.parse(s,url))
    fun parse(s:String,loc:String=url+"/checkout")=BundleOrderSummary.read(detail(),Jsoup.parse(s,loc))
}

class BundleOrderPreviewParserTest {
    private val f=BundleOrderFixture
    @Test fun requiresTheSinglePublishedBundleAction() {
        assertTrue(f.detail().advertisesBundleSummary)
        for(bad in listOf(f.parent.replace(f.action,""),f.parent.replace(f.action,f.action+f.action),f.parent.replace("/checkout","/checkout?offer=1"),
            f.parent.replace("class=\"enroll\"","hidden class=\"enroll\""),f.parent.replace("class=\"enroll__btn\"","onclick=\"test()\" class=\"enroll__btn\"")))
            assertFalse(f.detail(bad).advertisesBundleSummary)
    }
    @Test fun verifiesPublishedRowsAgainstTheSameBundlesFreshFee() {
        assertEquals(BundleOrderAmounts("৳৪,৫০০","-৳৪,০০০","৳৫০০"),f.parse(f.page))
        for(bad in listOf(f.page.replace(f.title,"Other"),f.page.replace("href=\""+f.path,"href=\"/bundles/other"),
            f.page.replace(f.discount,""),f.page.replace(f.discount,f.discount+f.discount),f.page.replace("class=\"checkout-summary__total\"","hidden class=\"checkout-summary__total\""),
            f.page.replace("মোট পরিশোধ","Shipping"),f.page.replace("৪,০০০","৪,০০১"),f.page.replace("৪,০০০","৩,৯০০").replace("৳৫০০","৳৬০০"),
            f.page.replace("৳৪,৫০০","৳৪৫,০"),f.page.replace("৳৫০০","<em>৳৫০০</em>"))) assertNull(f.parse(bad))
        assertNull(f.parse(f.page,f.url+"/checkout?coupon=1"))
        val changed=f.detail().copy(price="৳৬০০")
        assertNull(BundleOrderSummary.read(changed,Jsoup.parse(f.page,f.url+"/checkout")))
    }
}
