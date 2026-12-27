package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CourseRefundEntryScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val source=Site.CATALOG+"/policy-example"
    private val label="রিফান্ড পলিসি"
    private val anchor="""<a href="/refund">$label</a>"""
    private val group={ a:String -> """<div><h4>নীতিমালা</h4><ul><li>$a</li></ul></div>""" }
    private val content=AtomicReference(group(anchor))
    private val reads=AtomicInteger()
    private val external=mutableListOf<String>()
    private fun await(tag:String)=ui.waitUntil(20000) { ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun open() {
        ui.setContent { StudyTheme(true) {
            PublicCourseCatalog({}, { external.add(it) },load={ u -> check(u==Site.CATALOG);PublicCourseIndex(
                listOf(PublicCourse(source,"Policy example","","","","",false,"")),emptyList()) },loadDetail={ u ->
                check(u==source);reads.incrementAndGet()
                PublicCourseDetails.parse(u,Jsoup.parse("""<html><head><link rel="canonical" href="$u"></head><body>
                    <main><div class="container course-layout"><div class="course-main"><header class="course-head">
                    <h1 class="course-head__title">Policy example</h1></header></div>
                    <aside class="course-aside"><div class="price-card"><span class="price-card__final">৳১০</span></div></aside>
                    </div></main><footer>${content.get()}</footer></body></html>""",u))
            })
        } }
        await("public-course-search");ui.onNodeWithTag("public-course-search").performTextInput("Policy")
        ui.onNodeWithText("View details").performClick();await("public-course-detail")
    }
    private fun fee()=ui.onNodeWithTag("public-course-detail").performScrollToNode(hasText("Published price"))
    @Test fun withdrawnSourceOnTapCannotOpenAnOldPolicyOrStartAnExternalAction() {
        open();fee()
        val entry=ui.onNodeWithTag("course-refund-policy")
        ui.onNodeWithTag("public-course-detail").performScrollToNode(hasTestTag("course-refund-policy"))
        entry.assertHasClickAction()
        val before=reads.get();content.set(group("""<a href="/terms">শর্তাবলি</a>"""))
        entry.performClick();await("policy-link-unavailable")
        ui.onNodeWithTag("public-policy").assertDoesNotExist()
        ui.onNodeWithTag("public-services-official").assertDoesNotExist()
        ui.onNodeWithContentDescription("Back").assertIsDisplayed().performClick()
        await("public-course-detail")
        ui.onNodeWithContentDescription("Back").performClick();await("public-course-search")
        ui.onNodeWithTag("public-course-search").assertTextContains("Policy")
        ui.runOnIdle { assertTrue(reads.get()>before);assertTrue(external.isEmpty()) }
    }
    @Test fun nonPolicyGroupsAndMisleadingDestinationsDoNotAddCourseActions() {
        // Each snapshot retains the same title and price; only the claimed source link changes.
        content.set("<div><h4>Other section</h4>"+anchor+"</div>"+group("""<a href="/terms">$label</a>"""))
        open()
        val cases=listOf(group("""<a href="/refund?coupon=test">$label</a>"""),group(anchor+anchor),
            "<div hidden>"+group(anchor)+"</div>",group("""<a href="https://other.invalid/refund">$label</a>"""),
            group("""<a href="/refund" onclick="return false">$label</a>"""))
        for ((i,html) in (listOf(content.get())+cases).withIndex()) {
            if(i>0) {
                val before=reads.get();content.set(html);ui.onNodeWithContentDescription("Refresh").performClick()
                ui.waitUntil(15000){ reads.get()>before && ui.onAllNodesWithTag("public-course-detail").fetchSemanticsNodes().isNotEmpty() }
            }
            fee();ui.onNodeWithTag("course-refund-policy").assertDoesNotExist()
            ui.onNodeWithText("৳১০").assertExists()
        }
        ui.runOnIdle { assertTrue(external.isEmpty()) }
    }
}
