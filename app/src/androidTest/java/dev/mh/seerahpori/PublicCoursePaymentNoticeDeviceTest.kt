package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PublicCoursePaymentNoticeDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun guestCanReadThePublishersOwnPaymentNoteWithoutOpeningCheckout() {
        val url=Site.CATALOG+"/ummul-muminin-11"
        val ordinary=PublicCourseCategories.load(Site.CATALOG).items.filterNot { it.bundle }
        assertTrue(ordinary.any { it.url==url })
        var advertised=0
        var sourceText:String?=null
        for(item in ordinary){
            val doc=PublicCourseDetails.fetch(item.url)
            val notes=doc.select("main > .course-layout > aside.course-aside > .price-card > .enroll > p.enroll__note")
            if(notes.isEmpty()){
                assertNull(PublicCourseDetails.parse(item.url,doc).paymentNotice)
                continue
            }
            val witness=notes.single()
            val text=witness.ownText()
            assertTrue(witness.children().isEmpty() && text.contains("পেমেন্ট"))
            assertEquals("publisher vs native model",text,PublicCourseDetails.parse(item.url,doc).paymentNotice)
            if(item.url==url) sourceText=text
            advertised++
        }
        val expected=checkNotNull(sourceText) { "The tracked course no longer advertises the fee-card note" }
        fun await(tag:String)=ui.waitUntil(35000){ ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses")); ui.onNodeWithText("All courses").performClick()
        await("public-course-search"); ui.onNodeWithTag("public-course-search").performTextInput("উম্মুল")
        ui.onNodeWithTag("public-course-list").performScrollToNode(hasText("View details")); ui.onNodeWithText("View details").performClick()
        await("public-course-detail")
        ui.onNodeWithTag("public-course-detail").performScrollToNode(hasTestTag("course-payment-notice"))
        ui.onNodeWithTag("course-payment-notice").assertIsDisplayed().assertTextEquals(expected)
            .assert(SemanticsMatcher.keyNotDefined(androidx.compose.ui.semantics.SemanticsActions.OnClick))
        ui.onNodeWithText("Payment information from the publisher").assertExists()
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        await("public-course-search"); ui.onNodeWithTag("public-course-search").assertTextContains("উম্মুল")
        InstrumentationRegistry.getInstrumentation().sendStatus(2,android.os.Bundle().apply {
            putString("stream","Public ordinary courses with matching fee-card notice: $advertised/${ordinary.size}. Guest source shown exactly; native text only; Back restored search. No transaction or account flow.\n")
        })
    }
}
