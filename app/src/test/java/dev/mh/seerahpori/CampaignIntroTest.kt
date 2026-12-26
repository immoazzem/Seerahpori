package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class CampaignIntroTest {
    private val embed="https://iframe.mediadelivery.net/embed/123/11111111-2222-4333-8444-555555555555"
    private val frame="<iframe src='$embed?autoplay=false'></iframe>"
    private fun read(html:String,location:String=PublicCampaign.URL)=PublicCampaign.heroClip(Jsoup.parse(
        "<head><link rel=canonical href='/lp/quran-shikhi'></head><main><section class='lp-hero'>$html</section></main>",location))
    @Test fun acceptsOnlyAnUnambiguousPublicHeroWithPresentationFlags() {
        assertEquals(123L,read(frame)?.library)
        for(raw in listOf(frame+frame,frame.replace("<iframe","<iframe hidden"),frame.replace("autoplay=false","token=12345678"),
            frame.replace("autoplay=false","autoplay=true&amp;autoplay=false"),frame.replace(".net/",".net.invalid/"),
            frame.replace("<iframe","<iframe srcdoc='other'"),"<template>$frame</template>","<a href='/courses/quran-shikhi/preview/example'>Free class</a>"))
            assertNull(read(raw))
        assertNull(read(frame,Site.CATALOG))
    }
}
