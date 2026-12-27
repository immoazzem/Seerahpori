package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.junit.Assert.*
import org.junit.Test

class ScholarshipApplicationGuideTest : ScholarshipReceiveFixture() {
    @Test fun onlyTheAdvertisedCoursesPublicConfigurationSurvives() {
        val info=ScholarshipApplications.load(choice,{ catalog(card(path)) },{ detail(it) })
        assertEquals(listOf("Profile","Education","Background","Consent"),info.steps)
        assertEquals(listOf("Label name","Label phone","Label email","Label whatsapp","Label district"),info.fields.map { it.label })
        assertEquals("Phone guidance",info.fields[1].hint)
        assertEquals(listOf("North","South"),info.districts)
        assertEquals("Use the same number",info.sameLabel)
        assertEquals("Published award information",info.award)
        for(marker in listOf("do-not-copy-form-value","never-copy-hidden","not-a-read-route")) assertFalse(info.toString().contains(marker))
    }

    @Test fun withdrawnDuplicateRetitledOrUnavailableOffersAreRejectedBeforeTheDetailRead() {
        listOf(card("/scholarship/apply/course/different"),card(path)+card(path),card(path,"Changed"),card(path).replace("Offer is open","Closed"),card(path).replace("sch-card__cta","unknown")).forEach { rows ->
            var reads=0
            assertTrue(runCatching { ScholarshipApplications.load(choice,{ catalog(rows) },{ reads++;detail() }) }.isFailure)
            assertEquals(0,reads)
        }
    }

    @Test fun wrongCourseStepOrBoundFieldNeverProducesAPartialChecklist() {
        val edits:List<(Document)->Unit> = listOf(
            { it.selectFirst(".checkout-summary__name")!!.appendText(" changed") },
            { it.selectFirst("aside .sch-seats")!!.text("Different status") },
            { it.selectFirst("a.checkout__back")!!.attr("href","/scholarship") },
            { it.selectFirst(".ssp-stepper li")!!.attr("aria-current","false") },
            { it.selectFirst("label[for=ssp-phone]")!!.attr("for","other") },
            { it.selectFirst("#ssp-email")!!.attr("type","text") },
            { it.selectFirst("#ssp-whatsapp")!!.attr("disabled","") },
            { it.selectFirst("form")!!.append("<input type='text' id='new-field'>") },
            { it.selectFirst("label.ssp-tick")!!.attr("hidden","") },
            { it.selectFirst("aside .checkout-field__hint")!!.attr("aria-hidden","true") },
            { it.selectFirst("#ssp-district")!!.append("<option value='different'>South</option>") }
        )
        edits.forEachIndexed { i,edit -> val d=detail();edit(d);assertTrue("unsupported mutation $i",runCatching { ScholarshipApplications.parse(choice,d) }.isFailure) }
        assertTrue(runCatching { ScholarshipApplications.parse(choice,detail(Site.ROOT+"/scholarship/apply/course/different")) }.isFailure)
    }
}
