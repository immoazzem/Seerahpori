package dev.mh.seerahpori
import org.jsoup.nodes.Element
import org.junit.Assert.*
import org.junit.Test

class CampaignQuestionsTest {
    @Test fun twoObservedLayoutsKeepOrderedPublicAnswersAndDefault() {
        for(slug in listOf("seerah-shikkha","quran-shikhi")) {
            val faq=checkNotNull(CampaignQuestions.read(CampaignFaqFixture.choice(slug),CampaignFaqFixture.main(slug)))
            assertEquals(listOf(CampaignFaqRow("Sample question A","Sample answer A"),CampaignFaqRow("Sample question B","Sample answer B")),faq.entries)
            assertEquals(0,faq.initiallyOpen)
        }
    }
    @Test fun withdrawalAmbiguityHiddenControlsAndMixedContentFailClosed() {
        val c=CampaignFaqFixture.choice()
        fun refused(change:(Element)->Unit) {val m=CampaignFaqFixture.main();change(m);assertNull(CampaignQuestions.read(c,m))}
        refused { it.select(".faq").remove() }
        refused { it.select("details").last()!!.attr("open","") }
        refused { it.select(".faq").single().attr("style","display:none") }
        refused { it.select(".faq__answer").last()!!.attr("hidden","hidden") }
        refused { it.select(".faq__question").last()!!.text("Sample question A") }
        refused { it.select(".faq__answer").last()!!.append("<a href='/private'>More</a>") }
        refused { it.select(".faq__question").last()!!.append("<input>") }
        refused { it.select(".faq").single().append(it.select("details").first()!!.outerHtml()) }
        refused { it.append(it.select("section.ssp-faq").single().outerHtml()) }
        assertNull(CampaignQuestions.read(c,CampaignFaqFixture.main("quran-shikhi")))
    }
    @Test fun noOpenRowAndRevisedAnswerAreReadWithoutReusingStaleContent() {
        val m=CampaignFaqFixture.main()
        m.select("details").first()!!.removeAttr("open")
        m.select(".faq__answer").last()!!.text("New public guidance")
        val fresh=checkNotNull(CampaignQuestions.read(CampaignFaqFixture.choice(),m))
        assertEquals(-1,fresh.initiallyOpen)
        assertEquals("New public guidance",fresh.entries.last().answer)
    }
}
