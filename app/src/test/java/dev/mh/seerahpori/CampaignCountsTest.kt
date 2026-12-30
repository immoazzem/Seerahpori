package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class CampaignCountsTest {
    private val path="/scholarship/course/seerah-shikkha"
    private val c=CampaignChoice(Site.ROOT+path,"Specimen",17,23)
    private val presets=listOf(1,5,10,25,50,100)
    private fun doc()=Jsoup.parse("""<head><link rel="canonical" href="$path"></head><main><section id="course"><div class="ssp-course__card"><h3>Specimen</h3></div></section><div id="give"><div class="pkg-list" role="group">"""+
        presets.joinToString("") { n->"""<button class="pkg" type="button" aria-pressed="${n==1}"><span class="pkg__people">$n জন</span><span class="pkg__price">৳${17*n}</span></button>""" }+
        """</div><dl class="pkg-sum"><div><dt>একজনের জন্য আপনার অংশ</dt><dd>৳17</dd></div><div><dt>কতজন</dt><dd>1 জন</dd></div><div><dt>সীরাহ পড়ি দেবে</dt><dd>৳23</dd></div><div class="pkg-sum__total"><dt>আপনি দেবেন</dt><dd>৳17<small>≈ $1</small></dd></div></dl></div></main>""",c.url)
    private val row="""<li class="sch-card"><h3 class="gift-card__title">Specimen</h3><p class="sch-share">বাকি ৳23 দেবে সীরাহ পড়ি</p><p class="sch-card__price"><span class="sch-price-label">একজনের স্কলারশিপ</span><span>৳17</span></p><a class="sch-card__cta" href="$path">স্কলারশিপ দিন</a></li>"""
    private fun choices(html:String,where:String=Site.SCHOLARSHIP)=Jsoup.parse("<ul>"+html+"</ul>",where).let { CampaignCounts.choices(it,it.select("li")) }
    @Test fun exactShelfAndPublishedShares() {
        assertEquals(c,choices(row).values.single())
        val p=CampaignCounts.parse(c,doc())
        assertEquals(presets,p.counts);assertEquals(1700L to 2300L,p.totals(100))
        listOf(0,-1,2,Int.MAX_VALUE).forEach { assertNull(p.totals(it)) }
        assertNull(CountPreview(c.copy(donor=Long.MAX_VALUE),presets).totals(5))
        assertNull(CountPreview(c.copy(publisher=Long.MAX_VALUE),presets).totals(5))
    }
    @Test fun ambiguousHiddenAndForeignRowsGiveNoAction() {
        listOf(row+row,row+row.replace(path,"/scholarship/course/quran-shikhi"),row.replace("৳17","৳-1"),
            row.replace("৳23","৳2,3"),row.replace("class=\"sch-share\"","hidden class=\"sch-share\""),
            row.replace(path,path+"?count=5"),row.replace(path,"https://invalid.example"+path),
            row.replace(path,"/scholarship/give/course/seerah-shikkha")).forEach { assertTrue(choices(it).isEmpty()) }
        assertTrue(choices(row,Site.SCHOLARSHIP_APPLY).isEmpty())
    }
    @Test fun invalidSourceDoesNotLeaveUsablePresetOrTotals() {
        fun refused(change:(org.jsoup.nodes.Document)->Unit) {val d=doc();change(d);assertTrue(runCatching {CampaignCounts.parse(c,d)}.isFailure)}
        refused { it.setBaseUri(Site.SCHOLARSHIP) ; it.select("link").remove() }
        refused { it.select("link").attr("href","/scholarship/course/quran-shikhi") }
        refused { it.select("h3").single().text("Different") }
        refused { it.select(".pkg__price").last()!!.text("৳1699") }
        refused { it.select(".pkg__people").last()!!.text("2.5 জন") }
        refused { it.select(".pkg__people").last()!!.text("99999999999999999999 জন") }
        refused { it.select("button").last()!!.attr("aria-pressed","true") }
        refused { it.select("button").first()!!.attr("disabled","disabled") }
        refused { it.select("dl").attr("style","display: none") }
        refused { it.select("dd")[2].text("৳24") }
        refused { it.select(".pkg-sum__total dd").single().text("৳16") }
        refused { it.select("dl").append("<div><dt>Fee</dt><dd>৳2</dd></div>") }
    }
    @Test fun freshShelfMustMatchBeforeAnyDetailRead() {
        fun shelf(vararg values:CampaignChoice)=DiscoveryInfo(Site.SCHOLARSHIP,"","",values.map { DiscoveryCard(it.title,"",campaign=it) },emptyList())
        var reads=0
        listOf(shelf(),shelf(c,c),shelf(c.copy(title="Other")),shelf(c.copy(publisher=24)),shelf(c.copy(donor=18)),
            shelf(c).copy(route=Site.SCHOLARSHIP_APPLY)).forEach { stale->
            assertTrue(runCatching { CampaignCounts.load(c,{stale},{reads++;doc()}) }.isFailure)
        }
        assertEquals(0,reads)
        assertEquals(presets,CampaignCounts.load(c,{shelf(c)},{reads++;doc()}).counts);assertEquals(1,reads)
        val wrong=Jsoup.parse(doc().outerHtml(),Site.SCHOLARSHIP);assertTrue(runCatching {CampaignCounts.parse(c,wrong)}.isFailure)
    }
}
