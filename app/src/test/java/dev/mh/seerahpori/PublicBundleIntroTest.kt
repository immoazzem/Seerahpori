package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicBundleIntroTest {
    private val bundle=PublicCampaign.BUNDLE
    private fun section(key:String,title:String,paragraphs:String,extra:String="") =
        """<section class="course-block" aria-labelledby="$key" $extra>
        <h2 class="course-block__title" id="$key">$title</h2>$paragraphs</section>"""
    private fun p(text:String) = """<p class="course-block__text">$text</p>"""
    private fun detail(body:String,url:String=bundle)=PublicCourseDetails.parse(url,Jsoup.parse(
        """<main><div class="course-main"><header class="course-head"><h1 class="course-head__title">Study collection</h1></header>
        $body</div><aside class="price-card"><b class="price-card__final">৳৬০</b></aside></main>"""))
    private val long="বিস্তারিত ".repeat(120)+"শেষ কথা।"

    @Test fun readsBothFullIntroductionsWithTheirOwnHeadingsAndDoesNotDerivePriceFromProse() {
        val data=detail(section("about-heading","পরিচিতি",p("প্রকাশকের <strong>বর্ণনা</strong>।")+p(long))+
            section("includes-heading","ভেতরে কী আছে",p("আলাদা তালিকা দেখুন।")+
            """<ul><li><p class="course-block__text">Item metadata, not the intro.</p></li></ul>"""))
        assertEquals(listOf(PublicBundleIntro("পরিচিতি",listOf("প্রকাশকের বর্ণনা।",long),false),
            PublicBundleIntro("ভেতরে কী আছে",listOf("আলাদা তালিকা দেখুন।"),true)),data.bundleIntros)
        assertEquals("৳৬০",data.price); assertTrue(data.overview.isEmpty()); assertTrue(data.instructors.isEmpty())
    }

    @Test fun matchesVisibleDirectLabelledSectionsOnlyAndTreatsInlineLinksAsTextNotActions() {
        val about=section("about-heading","About",p("Read <a href='/checkout'>their summary</a> here."+
            "<span hidden>Not visible</span><button>Pay now</button>"))
        val includes=section("includes-heading","Included",p("First.")+p(" ")+p("Second."))
        val data=detail(section("about-heading","Hidden",p("No"),"hidden")+includes+
            "<aside>"+includes+"</aside>"+about+section("other-heading","Unrelated",p("No"))+
            """<div class="course-block"><p class="course-block__text">No</p></div>""")
        assertEquals(listOf(PublicBundleIntro("Included",listOf("First.","Second."),true),
            PublicBundleIntro("About",listOf("Read their summary here."),false)), data.bundleIntros)
        assertTrue(data.included.isEmpty()); assertNull(data.relatedBundle)
    }

    @Test fun ambiguousDuplicateMismatchedAndAbsentFieldsFailClosedWithoutErasingPrices() {
        val about=section("about-heading","About",p("Text"))
        val malformed=section("includes-heading","Contents",p("Other text")).replace("id=\"includes-heading\"","id=\"other\"")
        val data=detail(about+about+malformed)
        assertTrue(data.bundleIntros.isEmpty()); assertEquals("৳৬০",data.price)
        assertTrue(detail(about,Site.CATALOG+"/ordinary").bundleIntros.isEmpty())
        assertTrue(detail(section("about-heading","",p("No"))+section("includes-heading","Contents",p(" "))).bundleIntros.isEmpty())
    }
}
