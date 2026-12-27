package dev.mh.seerahpori

import android.os.Bundle
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CourseRefundEntryDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun guestReadsTheLinkedRefundRulesAndReturnsToTheSameCourseFeeAndSearch() {
        val source=Site.CATALOG+"/ummul-muminin-11"
        val ordinary=PublicCourseCategories.load(Site.CATALOG).items.filterNot {it.bundle}
        assertTrue(ordinary.any {it.url==source})
        fun report(line:String)=InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply {putString("stream",line+"\n")})
        var witnessed=0
        for(course in ordinary) {
            val doc=PublicCourseDetails.fetch(course.url)
            val links=doc.select("footer a[href]").filter { it.absUrl("href")==Site.REFUND && it.ownText()=="রিফান্ড পলিসি" }
            if(links.isNotEmpty()) {
                witnessed++
                report("Public course "+course.url.substringAfterLast('/')+": "+links.size+" footer refund links; parents "+links.first().parents().take(6).joinToString("/") { it.tagName()+"."+it.className() }+".")
            }
            if(course.url==source) assertTrue("The live reference course must advertise its own refund link",links.isNotEmpty())
        }
        val doc=PublicServices.fetch(Site.REFUND)
        val title=doc.select("main.legal article.legal__doc h1").single().text()
        val sections=doc.select("main.legal article.legal__doc .legal__section > h2").map {it.text()}
        assertTrue(sections.size>=2)
        fun awaitTag(tag:String)=ui.waitUntil(35000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        fun feeLink()=ui.onNodeWithTag("course-refund-policy")
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"));ui.onNodeWithText("All courses").performClick()
        awaitTag("public-course-search");ui.onNodeWithTag("public-course-search").performTextInput("উম্মুল")
        ui.onNodeWithTag("public-course-list").performScrollToNode(hasText("View details"))
        ui.onNodeWithText("View details").performClick();awaitTag("public-course-detail")
        ui.onNodeWithTag("public-course-detail").performScrollToNode(hasTestTag("course-refund-policy"))
        feeLink().assertIsDisplayed();val y=feeLink().fetchSemanticsNode().boundsInRoot.top
        feeLink().performClick();awaitTag("public-policy")
        ui.onNodeWithTag("policy-tab-refund").assertIsSelected()
        ui.onNode(hasText(title) and hasAnyAncestor(hasTestTag("public-policy"))).assertIsDisplayed()
        ui.onNodeWithTag("public-policy").performScrollToNode(hasText(sections[1]))
        ui.onNodeWithText(sections[1]).assertIsDisplayed()
        deviceBack()
        awaitTag("public-course-detail");feeLink().assertIsDisplayed()
        val restored=feeLink().fetchSemanticsNode().boundsInRoot.top
        assertTrue("Course fee link moved on Back: "+y+" to "+restored,abs(y-restored)<=3f)
        deviceBack()
        awaitTag("public-course-search");ui.onNodeWithTag("public-course-search").assertTextContains("উম্মুল")
        report("Verified official refund link for "+witnessed+"/"+ordinary.size+" ordinary courses; Home to course to refund and back: "+y+" -> "+restored+" px, original catalog query retained. No checkout or account action.")
    }
    private fun deviceBack() {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
    }
}
