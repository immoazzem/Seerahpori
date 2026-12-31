package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

internal object BreakdownFixture {
    val c=CampaignChoice(Site.ROOT+"/scholarship/course/seerah-shikkha","Specimen",17,23)
    fun block(quran:Boolean=false):String {
        val entries=if(quran) listOf("কোর্সের নিয়মিত দাম" to "<del>৳১২০</del>","স্কলারশিপে একজনের খরচ" to "৳৪০","সীরাহ পড়ির অংশ" to "৳২৩","শিক্ষার্থীর খরচ" to "৳০","আপনার অংশ" to "৳১৭")
        else listOf("কোর্সের নিয়মিত মূল্য" to "<del>৳১২০</del>","স্কলারশিপে একজনের খরচ" to "৳৪০","আপনি দেবেন" to "৳১৭","সীরাহ পড়ি দেবে" to "৳২৩","শিক্ষার্থী দেবেন" to "৳০")
        return "<section id='how'><h2>একজনের স্কলারশিপের হিসাব</h2><dl>"+entries.joinToString("") { (k,v)->"<div><dt>$k</dt><dd>$v</dd></div>" }+"</dl></section>"
    }
    fun doc(markup:String,quran:Boolean=false):org.jsoup.nodes.Document {
        val p=if(quran) "/scholarship/course/quran-shikhi" else "/scholarship/course/seerah-shikkha"
        val h=if(quran) "<div class='qsp-course__card'><h2 class='qsp-title'>Specimen</h2></div>" else "<div class='ssp-course__card'><h3>Specimen</h3></div>"
        val btn=listOf(1,5,10,25,50,100).joinToString("") { n->"<button class='pkg' type='button' aria-pressed='${n==1}'><span class='pkg__people'>$n জন</span><span class='pkg__price'>৳${17*n}</span></button>" }
        return Jsoup.parse("""<head><link rel="canonical" href="$p"></head><main><section id="course">$h</section>$markup<section id="give"><div class="pkg-list" role="group">$btn</div><dl class="pkg-sum"><div><dt>একজনের জন্য আপনার অংশ</dt><dd>৳17</dd></div><div><dt>কতজন</dt><dd>1 জন</dd></div><div><dt>সীরাহ পড়ি দেবে</dt><dd>৳23</dd></div><div class="pkg-sum__total"><dt>আপনি দেবেন</dt><dd>৳17<small>≈ $1</small></dd></div></dl></section></main>""",Site.ROOT+p)
    }
}
class CampaignBreakdownTest {
    private val f=BreakdownFixture
    @Test fun twoLayoutsKeepOnlyTheirOwnFivePublishedAmounts() {
        for(q in listOf(false,true)) {
            val d=f.doc(f.block(q),q);val plan=CampaignCounts.parse(f.c.copy(url=d.location()),d)
            assertEquals(CampaignCost(120,40,0),plan.cost)
            assertEquals(85L to 115L,plan.totals(5))
        }
    }
    @Test fun ambiguousHiddenChangedAndWithdrawnTermsDoNotHideTheSeparatePresetPreview() {
        val b=f.block()
        for(s in listOf("",b+b,b.replace("<dl>","<dl hidden>"),b.replace("৳০","<span hidden>৳০</span>"),b.replace("৳১৭","৳১৮"),b.replace("৳৪০","৳৪১"),b.replace("৳০",""),b.replace("৳০","−৳১"),b.replace("শিক্ষার্থী দেবেন","আপনি দেবেন"),b.replace("একজনের স্কলারশিপের হিসাব","Old rates"),f.block(true))) {
            val p=CampaignCounts.parse(f.c,f.doc(s));assertNull(s,p.cost);assertEquals(17L to 23L,p.totals(1))
        }
    }
}

// Run only in this explicitly opted-in QA workflow. No private account, cookies or checkout.
class CampaignBreakdownLiveSourceTest {
    @Test fun compareBothActualAnonymousCampaignDocuments() {
        org.junit.Assume.assumeTrue(System.getenv("SEERAH_LIVE_PUBLIC_BREAKDOWN")=="1")
        val choices=PublicDiscovery.load(Site.SCHOLARSHIP).cards.mapNotNull { it.campaign }
        assertEquals(setOf("seerah-shikkha","quran-shikhi"),choices.map { it.url.substringAfterLast('/') }.toSet())
        assertEquals(2,choices.size)
        choices.forEach { c->
            val d=CampaignCounts.fetch(c.url);val result=CampaignCounts.parse(c,d)
            val regular=if(c.url.endsWith("/quran-shikhi")) "কোর্সের নিয়মিত দাম" else "কোর্সের নিয়মিত মূল্য"
            val learner=if(c.url.endsWith("/quran-shikhi")) "শিক্ষার্থীর খরচ" else "শিক্ষার্থী দেবেন"
            val table=d.select("dl").single { dl->dl.select("dt").any { it.text()==regular } }
            fun independentlyRead(label:String):Long {
                val term=table.select("dt").single { it.text()==label }
                val dd=term.nextElementSibling()!!;assertEquals("dd",dd.normalName())
                val v=dd.text().removePrefix("৳").replace(",","")
                return v.map { it.digitToInt() }.joinToString("").toLong()
            }
            val expected=CampaignCost(independentlyRead(regular),independentlyRead("স্কলারশিপে একজনের খরচ"),independentlyRead(learner))
            assertEquals(c.url,expected,result.cost)
            println("PUBLIC_BREAKDOWN ${c.url} regular=${expected.regular} scholarship=${expected.scholarship} donor=${c.donor} publisher=${c.publisher} learner=${expected.learner}")
        }
    }
}
