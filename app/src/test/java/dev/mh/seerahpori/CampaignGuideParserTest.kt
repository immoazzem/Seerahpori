package dev.mh.seerahpori

import java.time.Instant
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class CampaignGuideParserTest {
    private fun section(id:String,content:String,heading:String=id,outer:String="")=
        "<section class=lp-section aria-labelledby='$id' $outer><div class='container lp-narrow'><h2 class=lp-title id='$id'>$heading</h2>$content</div></section>"
    private fun read(html:String)=PublicCampaign.parse(Jsoup.parse("<link rel=canonical href='/lp/quran-shikhi'><main><section class=lp-hero><h1 class=lp-hero__title>Hero</h1><p class=lp-hero__highlight>Hero only</p></section>$html</main>"),Instant.EPOCH).guide
    private fun faq(rows:String)=section("lp-faq","<div class=faq>$rows</div>")
    private fun row(q:String,a:String,attrs:String="")="<details class=faq__item $attrs><summary class=faq__question><span>$q</span><span class=faq__icon aria-hidden=true>icon</span></summary><p class=faq__answer>$a</p></details>"
    private fun points(id:String="lp-learn",cls:String="lp-checks",values:String="<li>First</li><li>Last</li>")=
        section(id,"<ul class='$cls'>$values</ul>")

    @Test fun distinctPublishedQuestionPairsRetainOrderDefaultDisclosureAndVisibleInlineCopy() {
        val guide=read(faq(row("First?","Public <strong>answer</strong><span hidden> leak</span>")+row("Second?","Two","open")))
        assertEquals("lp-faq",guide.faqHeading)
        assertEquals(listOf(CampaignQuestion("First?","Public answer",false),CampaignQuestion("Second?","Two",true)),guide.questions)
    }
    @Test fun unrelatedDuplicateOrMislabelledSectionsCannotSupplyQuestionsAndDoNotHideOtherGroups() {
        val valid=faq(row("Q?","Visible"))
        for(bad in listOf(valid+valid,valid.replace("id='lp-faq'","id='other'"),"<aside>$valid</aside>",valid.replace("class=lp-title","class=other"),
            valid.replace("class=faq__question","class=other"),valid.replace("<summary ","<div ").replace("</summary>","</div>"),valid.replace("<div class=faq>","<form class=faq>"))) {
            val data=read(bad+points());assertTrue(data.questions.isEmpty());assertEquals("lp-learn",data.sections.single().title)
        }
    }
    @Test fun duplicateQuestionCannotBorrowAnAnswerAndOneInvalidRowCannotPoisonItsNeighbors() {
        val q=read(faq(row("Same?","One")+row("Same?","Two")+row("Other?","Valid"))).questions
        assertEquals(listOf(CampaignQuestion("Other?","Valid",false)),q)
    }
    @Test fun scriptsInteractiveAlternativesHiddenControlsAndNestedAnswerAreNotDisclosures() {
        val normal=row("Q?","Visible")
        for(bad in listOf(normal.replace("<summary ","<summary onclick='return false' "),normal.replace("<details ","<details inert "),normal.replace("<details ","<details name='exclusive' "),
            normal.replace("class=faq__question","class=faq__question aria-disabled=true"),normal.replace("<p ","<div><p ").replace("</p>","</p></div>"),
            normal.replace("<span>Q?","<span><a href='/checkout'>Q?</a>"),normal.replace("Visible","<input value='hidden'><button>Pay</button>"),
            normal.replace("<p ","<p style='visibility:hidden' "),normal.replace("<span>Q?","<span style='display:none'>Q?"),
            normal.replace("<p ","<p onclick='mutate()' "))) {
            assertTrue(bad,read(faq(bad)).questions.isEmpty())
        }
        assertTrue(read("<script type='application/ld+json'>Q? Visible</script>"+faq(row("",""))).empty)
    }
    @Test fun rolesFocusEditableAndDisabledDescendantsCannotSupplyStaticOrInteractiveGuideCopy() {
        val n=row("Q?","Visible")
        for(bad in listOf(n.replace("<p ","<p role=button tabindex=0 "),n.replace("<span>Q?","<span contenteditable>Q?"),
            n.replace("Visible","Published <span aria-disabled=true>blocked</span>"),
            n.replace("Visible","Published <span disabled>blocked</span>"),n.replace("<summary ","<summary tabindex=-1 "),
            n.replace("<details ","<details contenteditable "),n.replace("<summary ","<summary role=switch "))) {
            assertTrue(bad,read(faq(bad)).questions.isEmpty())
        }
        assertTrue(read(points(values="<li role=button tabindex=0>Not a reading row</li>")).empty)
    }
    @Test fun onlyDirectOutcomeAndAudienceRowsMatchAndHiddenOrOversizeOnesDoNotBecomeText() {
        val g=read(points(values="<li><svg aria-hidden=true><title>Icon</title></svg>Learning</li><li hidden>Secret</li><li style='display:none'>Hidden</li><li><button>Pay</button></li><li>"+"x".repeat(6000)+"</li>")+
            points("lp-audience","lp-checks lp-checks--cards","<li>For <em>beginners</em></li>"))
        assertEquals(listOf("Learning","For beginners"),g.sections.flatMap { it.rows }.map { it.text })
        assertTrue(read(points("lp-audience","lp-checks")).empty)
    }
    @Test fun introOverviewUsesItsOwnLeadPointsAndOptionalTitledFeaturePairsNotTheHeroOrAnotherCampaign() {
        val intro="<section class=lp-section aria-labelledby=lp-intro><div class='container lp-narrow'><div class=lp-intro><h2 class=lp-title id=lp-intro>About</h2><p class=lp-intro__lead>Guide lead</p><ul class=lp-intro__points><li><span>icon</span><p>Point</p></li></ul></div><h2 class='lp-title lp-title--center'>Includes</h2><ul class=lp-features><li class=lp-feature><span class=lp-feature__title>Label</span><span class=lp-feature__text>Detail</span></li><li class=lp-feature><span class=lp-feature__title>No detail</span></li></ul></div></section>"
        val g=read(intro)
        assertEquals(listOf("About","Includes"),g.sections.map { it.title })
        assertEquals(listOf("Guide lead","Point","Detail"),g.sections.flatMap{it.rows}.map{it.text})
        assertEquals("Label",g.sections.last().rows.single().label)
        assertTrue(read(intro.replace("id=lp-intro","id=wrong")).empty)
    }
    @Test fun teacherIsOnlyTheNamedCardsDirectVisibleBiographyNeverTheCollapsedReadMoreOrAnotherPerson() {
        val card="<li class=lp-teacher><div class=lp-teacher__body><h3 class=lp-teacher__name>Name</h3><p class=lp-teacher__role>Role</p><p class=lp-teacher__bio>Public bio</p><div hidden><p class=lp-teacher__bio>Not initially visible</p></div><button>Read more</button></div></li>"
        val g=read(section("lp-instructor","<ul class=lp-teachers>"+card+card.replace("<h3 class=lp-teacher__name>Name</h3>","")+"</ul>"))
        assertEquals(listOf("Name","Role","Public bio"),g.sections.single().rows.flatMap { listOf(it.label,it.text) }.filter { it.isNotEmpty() })
    }
    @Test fun wrongCanonicalFailsBeforeGuideExtractionAndWithdrawalLeavesNoStaleRows() {
        val good=faq(row("Old?","Old answer"))+points()
        assertFalse(read(good).empty);assertTrue(read("").empty)
        assertFailsWithIllegalArgument { PublicCampaign.parse(Jsoup.parse("<link rel=canonical href='/another'><main>$good</main>"),Instant.EPOCH) }
    }
    private fun assertFailsWithIllegalArgument(block:()->Unit) { try {block();fail("wrong campaign accepted")} catch(expected:IllegalArgumentException){} }
}
