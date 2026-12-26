package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class CampaignInstructorParserTest {
    private val key=CampaignInstructorKey("Teacher A","Role A",listOf("Public excerpt"))
    private val control="<button class='lp-more' type='button' aria-expanded='false' aria-controls='dynamic-1'>আরও পড়ুন<svg aria-hidden='true'><path d='M1 2'/></svg></button>"
    private val panel="<div id='dynamic-1' hidden><p class='lp-teacher__bio'>First paragraph.\n\nSecond paragraph.\n\nThird paragraph.</p></div>"
    private fun teacher(after:String=panel+control,name:String="Teacher A",role:String="Role A",teaser:String="Public excerpt")=
        "<li class=lp-teacher><div class=lp-teacher__body><h3 class=lp-teacher__name>$name</h3><p class=lp-teacher__role>$role</p><p class=lp-teacher__bio>$teaser</p>$after</div></li>"
    private fun page(cards:String=teacher(),outside:String="")=Jsoup.parse(
        "<link rel=canonical href='/lp/quran-shikhi'><main><section class=lp-hero><h1 class=lp-hero__title>Campaign</h1><p class=lp-hero__highlight>Intro</p></section>"+
        "<section class=lp-section aria-labelledby=lp-instructor><div class='container lp-narrow'><h2 class=lp-title id=lp-instructor>Faculty</h2><ul class=lp-teachers>$cards</ul></div></section></main>$outside")
    private fun keys(cards:String=teacher(),outside:String="")=PublicCampaign.parse(page(cards,outside),java.time.Instant.EPOCH).guide.sections.flatMap { it.rows }.mapNotNull { it.instructor }
    private fun lines(cards:String=teacher(),outside:String="")=PublicCampaign.readInstructor(page(cards,outside),key)
    @Test fun initialGuideHasOnlyTheVisibleIdentityAndDoesNotStoreAnyOfTheDisclosureText() {
        val g=PublicCampaign.parse(page(),java.time.Instant.EPOCH).guide
        assertEquals(listOf(key),keys())
        assertEquals(listOf("Role A","Public excerpt"),g.sections.single().rows.map {it.text})
        assertFalse(g.toString().contains("First paragraph"))
    }
    @Test fun readingAfterSelectionUsesTheNewPagesOwnBindingAndPreservesTheThreeParagraphs() {
        assertEquals(listOf("First paragraph.","Second paragraph.","Third paragraph."),lines())
        val alternate=teacher().replace("dynamic-1","new-render-id").replace("First paragraph.","Fresh body.")
        assertEquals(listOf("Fresh body.","Second paragraph.","Third paragraph."),lines(alternate))
        assertNull(lines(teacher(name="Teacher B")));assertNull(lines(teacher(role="Role B")));assertNull(lines(teacher(teaser="Changed excerpt")))
    }
    @Test fun removalOrAmbiguousBindingDoesNotUseAnOrphanAnAdjacentTeacherOrASiteWideDuplicateId() {
        val other=teacher(name="Teacher B").replace("dynamic-1","dynamic-2")
        for(cards in listOf(teacher(panel),teacher(control),teacher(panel+control.replace("dynamic-1","other")),teacher(control+panel),
            teacher(panel+"<p>Another item</p>"+control),teacher(panel+control+control),teacher(panel+panel+control),
            teacher(panel+control.replace("dynamic-1","dynamic-2"))+other,teacher()+teacher().replace("dynamic-1","dynamic-2"))) {
            assertNull(lines(cards));assertFalse(keys(cards).contains(key))
        }
        assertNull(lines(outside="<aside id='dynamic-1'>Unrelated</aside>"));assertTrue(keys(outside="<aside id='dynamic-1'>Unrelated</aside>").isEmpty())
        assertNull(lines(teacher(control),panel));assertTrue(keys(teacher(control),panel).isEmpty())
    }
    @Test fun disabledHiddenRelabelledOrRepurposedButtonsAreNotEvidenceOfDisclosure() {
        for(button in listOf(control.replace("আরও পড়ুন","Other action"),control.replace("type='button'","type='submit'"),control.replace("false","true"),
            control.replace("<button ","<button disabled "),control.replace("<button ","<button hidden "),control.replace("<button ","<button role='link' "),
            control.replace("<button ","<button aria-label='Buy' "),control.replace("<button ","<button onclick='return false' "),control.replace("<button ","<button data-action='submit' "),
            control.replace("lp-more","lp-more sr-only"),control.replace("<svg aria-hidden='true'>","<svg>"),control.replace("আরও পড়ুন","<span hidden>আরও পড়ুন</span>"))) {
            assertNull(lines(teacher(panel+button)));assertTrue(keys(teacher(panel+button)).isEmpty())
        }
    }
    @Test fun onlyTheOrdinaryTextPanelIsReadableAndHiddenSiblingsAreNeverConcatenated() {
        for(p in listOf(panel.replace(" hidden",""),panel.replace(" hidden"," hidden aria-hidden='true'"),panel.replace(" hidden"," hidden style='display:none'"),
            panel.replace("<p ","<p hidden "),panel.replace("<p ","<p aria-hidden='true' "),panel.replace("class='lp-teacher__bio'","class='lp-teacher__bio hidden'"),
            panel.replace("First paragraph.","<a href='/account'>First paragraph.</a>"),panel.replace("First paragraph.","<span hidden>Hidden</span>"),
            panel.replace("First paragraph.","<button>Read</button>"),panel.replace("<p ","<p tabindex=0 "),panel.replace("</p>","</p><p>Other</p>"),
            panel.replace("><p",">Stray text<p"),panel.replace("First paragraph.","x".repeat(9000)))) assertNull(lines(teacher(p+control)))
        assertNull(lines(teacher(panel+control).replace("<li class=lp-teacher>","<li class=lp-teacher inert>")))
        val decoy="<div hidden id='other'><p class=lp-teacher__bio>Secret sibling</p></div>"
        assertEquals(listOf("First paragraph.","Second paragraph.","Third paragraph."),lines(teacher(panel+control+decoy)))
    }
    @Test fun changedDisclosureSemanticsOrCompetingReferenceCannotBorrowTheValidatedPublicExcerpt() {
        val candidates=listOf(
            teacher(panel.replace(" hidden"," hidden='until-found'")+control),
            teacher("<p class=lp-teacher__bio><a href='/account'>Unrelated teaser</a></p>"+panel+control),
            teacher(panel+control.replace("<path d='M1 2'/>","<path d='M1 2' onclick='differentAction()'/>")),
        )
        for(card in candidates) {
            assertNull("altered disclosure was readable",lines(card))
            assertTrue("altered disclosure was advertised",keys(card).isEmpty())
        }
        val competing="<button aria-controls='another dynamic-1'>Different control</button>"
        assertNull(lines(outside=competing));assertTrue(keys(outside=competing).isEmpty())
    }
    @Test fun aSkippedTeaserBeforeOrAnUnrelatedTeaserAfterTheActualControlMustNotAcquireTheAction() {
        val malformed=teacher("<p class=lp-teacher__bio><a href='/account'>Other teaser</a></p>"+panel+control)
        assertTrue("skipped teaser must not bind",keys(malformed).isEmpty());assertNull(lines(malformed))
        val misplaced=teacher(panel+control+"<p class=lp-teacher__bio>Unrelated text after toggle</p>")
        assertTrue("a later teaser must not acquire the control",keys(misplaced).isEmpty())
    }
    @Test fun wrongCanonicalDuplicateSectionOrHiddenInstructorSectionIsRejected() {
        val wrong=page();wrong.selectFirst("link[rel=canonical]")!!.attr("href","/lp/another")
        assertNull(PublicCampaign.readInstructor(wrong,key))
        val dupe=page();dupe.selectFirst("main")!!.appendChild(dupe.selectFirst("section[aria-labelledby]")!!.clone())
        assertNull(PublicCampaign.readInstructor(dupe,key))
        val hidden=page();hidden.selectFirst("section[aria-labelledby]")!!.attr("aria-hidden","true")
        assertNull(PublicCampaign.readInstructor(hidden,key))
    }
}
