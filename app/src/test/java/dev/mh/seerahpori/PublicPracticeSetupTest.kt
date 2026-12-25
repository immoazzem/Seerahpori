package dev.mh.seerahpori

import org.junit.Test
import org.junit.Assert.*

class PublicPracticeSetupTest {
    private fun reject(edit:(org.jsoup.nodes.Document)->Unit) {
        val doc=PublicPracticeFixture.doc()
        edit(doc)
        assertThrows(IllegalArgumentException::class.java) { PublicServices.practice(doc) }
    }
    @Test fun missingOrAmbiguousPressedChoiceIsNotGuessed() {
        for(group in listOf(".cq-tiles--4",".cq-tiles--3")) {
            reject { d -> d.select("$group button").forEach { it.attr("aria-pressed","false") } }
            reject { d -> d.select("$group button")[1].attr("aria-pressed","true") }
            reject { d -> d.select("$group button")[1].removeAttr("aria-pressed") }
            reject { d -> d.select("$group button")[1].attr("aria-pressed","mixed") }
        }
    }
    @Test fun aSubmitOrDisabledControlCannotBecomeALocalChoice() {
        reject { it.selectFirst(".cq-tiles--4 button")!!.attr("type","submit") }
        reject { it.selectFirst(".cq-tiles--3 button")!!.attr("disabled","") }
        reject { it.selectFirst(".cq-tiles--4 button")!!.attr("aria-disabled","true") }
    }
    @Test fun changedOrMixedGroupsAreNotPresentedAsValid() {
        reject { it.selectFirst(".cq-tiles--4 button")!!.wrap("<div></div>") }
        reject { it.selectFirst(".cq-tiles--3")!!.append("<a href='/unrelated'>Other action</a>") }
        reject { it.selectFirst(".cq-tiles--3 button")!!.removeClass("cq-tile--size") }
    }
    @Test fun changingWebsiteDefaultsAreUsedInsteadOfGuessingFirst() {
        for(level in 0..3) for(length in 0..2) {
            val info=PublicServices.practice(PublicPracticeFixture.doc(level,length))
            assertEquals(PublicPracticeFixture.levels[level],info.difficulties.single { it.defaultSelected }.title)
            assertEquals(PublicPracticeFixture.lengths[length],info.lengths.single { it.defaultSelected }.title)
        }
    }
    @Test fun canonicalGuestLandingOnlyAndNoPersonalFormValues() {
        val info=PublicServices.practice(PublicPracticeFixture.doc())
        assertEquals(PublicPracticeFixture.levels,info.difficulties.map { it.title })
        assertEquals(PublicPracticeFixture.lengths,info.lengths.map { it.title })
        assertFalse(info.toString().contains("ignored-"))
        assertTrue(PublicServices.allowed(Site.QUIZ))
        listOf("/start","?level=advanced","/attempt").forEach { assertFalse(PublicServices.allowed(Site.QUIZ+it)) }
    }
}
