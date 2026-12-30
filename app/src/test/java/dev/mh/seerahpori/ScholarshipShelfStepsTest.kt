package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.junit.Assert.*
import org.junit.Test

class ScholarshipShelfStepsTest {
    private fun read(d:Document, route:String=Site.SCHOLARSHIP)=PublicDiscovery.parse(route,d)
    private fun fixture(route:String=Site.SCHOLARSHIP,mode:String="listed")=ScholarshipShelfFixture.page(route,mode)
    @Test fun givesTheOrderedStepsForTheActiveTabWithoutConfusingThemWithEligibility() {
        val give=read(fixture())
        assertEquals(listOf("১. Choose a specimen","২. Set the example count","৩. The publisher checks the sample"),give.scholarshipSteps)
        assertTrue(give.notices.isEmpty())
        val receive=read(fixture(Site.SCHOLARSHIP_APPLY),Site.SCHOLARSHIP_APPLY)
        assertEquals(listOf("১. Choose a specimen","২. Describe a practice request","৩. If accepted, await the sample notice"),receive.scholarshipSteps)
        assertEquals(listOf("Synthetic selection notice"),receive.notices)
    }
    @Test fun rereadsChangedPublishedTextAndLengthWithoutExpectingThreeStages() {
        val d=fixture(mode="revised")
        assertEquals(listOf("১. Read the revised instructions","২. Check the revised terms"),read(d).scholarshipSteps)
        d.selectFirst("ol")!!.child(1).after("<li><span>৩</span>Another stage</li>")
        assertEquals("৩. Another stage",read(d).scholarshipSteps.last())
    }
    @Test fun removedDuplicatedOrCrossTabContentCannotBorrowTheOtherCatalogsInstructions() {
        for(mode in listOf("withdrawn","duplicate","mixed","elsewhere")) {
            val info=read(fixture(mode=mode))
            assertEquals(mode,emptyList<String>(),info.scholarshipSteps)
            assertEquals(mode,"Sample course",info.cards.single().title)
        }
        val d=fixture(mode="withdrawn")
        d.selectFirst(".sch-card")!!.append("<ol class='sch-steps'><li><span>১</span>Not the public guide</li></ol>")
        assertTrue(read(d).scholarshipSteps.isEmpty())
    }
    @Test fun wrongOrDuplicateCurrentTabAndConflictingCanonicalWithholdTheList() {
        fun check(change:(Document)->Unit) {
            val d=fixture();change(d);assertTrue(read(d).scholarshipSteps.isEmpty())
        }
        check { it.selectFirst("a.is-active")!!.removeAttr("aria-current") }
        check { it.select("a").last()!!.attr("aria-current","page") }
        check { it.selectFirst("a.is-active")!!.text("স্কলারশিপ নিন") }
        check { it.selectFirst("a.is-active")!!.attr("style","visibility: hidden !important") }
        check { it.head().append("<link rel='alternate CANONICAL' href='${Site.SCHOLARSHIP_APPLY}'>") }
        check { it.head().append("<link rel='canonical' href='${Site.SCHOLARSHIP}'><link rel='canonical' href='${Site.SCHOLARSHIP}'>") }
        val d=fixture();d.head().append("<link rel='canonical' href='${Site.SCHOLARSHIP}'>")
        assertEquals(3,read(d).scholarshipSteps.size)
    }
    @Test fun aHiddenInteractiveReorderedOrAmbiguousStepNeverYieldsAPartialGuide() {
        for(row in listOf("<li hidden><span>২</span>Hidden</li>","<li><span>২</span><button>Start</button></li>",
            "<li><span>৩</span>Wrong order</li>","<li>Before<span>২</span>After</li>","<li><span hidden>২</span>Missing number</li>",
            "<li><span>২</span>Choose a specimen</li>","<li><span>২</span></li>","<li><span>২</span>"+"x".repeat(401)+"</li>")) {
            val d=fixture();val old=d.selectFirst("ol")!!.child(1);old.before(row);old.remove()
            assertEquals(row,emptyList<String>(),read(d).scholarshipSteps)
        }
        val d=fixture();d.selectFirst(".sch-products__head")!!.attr("inert","")
        assertTrue(read(d).scholarshipSteps.isEmpty())
    }
    @Test fun identifiedHeadingAndDirectListAreRequiredBeforeRenderingTheGuide() {
        fun check(change:(Document)->Unit) {
            val d=fixture();change(d);assertTrue(read(d).scholarshipSteps.isEmpty())
        }
        check { it.selectFirst("ol")!!.wrap("<div></div>") }
        check { it.selectFirst("section#products")!!.removeAttr("aria-labelledby") }
        check { it.selectFirst("main")!!.append("<div id='sch-products-title'>Unrelated heading</div>") }
        check { it.selectFirst("ol")!!.attr("reversed","") }
    }
}
