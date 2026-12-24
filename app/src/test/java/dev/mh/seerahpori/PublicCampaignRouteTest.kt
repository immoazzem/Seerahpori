package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicCampaignRouteTest {
    private val campaign=Site.ROOT+"/lp/quran-shikhi"
    private val bundle=Site.ROOT+"/bundles/quran-shikhi-bundle"
    private fun entry(source:String, target:String):String? {
        val doc=Jsoup.parse("<main><h1 class='course-head__title'>Sample</h1><a class='bundle-course__link' href='"+target+"'><span class='bundle-course__title'>Item</span></a></main>")
        return PublicCourseDetails.parse(source,doc).included.single().url
    }
    @Test fun actualPublishedCampaignReachedFromTheCorrectBundle() {
        assertEquals(campaign,entry(bundle,"/lp/quran-shikhi")); assertEquals(campaign,entry(bundle,campaign))
    }
    @Test fun otherBundlesHostsQueriesAndActionUrlsStayUnavailable() {
        assertNull(entry(Site.ROOT+"/bundles/other","/lp/quran-shikhi"))
        for(bad in listOf("/lp/other","/lp/quran-shikhi?coupon=A","/lp/quran-shikhi#buy",
            "https://example.invalid/lp/quran-shikhi","/lp/quran-shikhi/checkout")) assertNull(entry(bundle,bad))
    }
}
