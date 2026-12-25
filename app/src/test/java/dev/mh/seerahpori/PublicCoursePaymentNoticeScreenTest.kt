package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.util.concurrent.atomic.AtomicReference
import org.jsoup.Jsoup
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PublicCoursePaymentNoticeScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun noticeIsReadOnlyAndRefreshRemovesWithdrawnCopy() {
        val source=courses.last().url
        val first="কার্ড দিয়ে পেমেন্ট করুন।"
        val field=AtomicReference("""<p class="enroll__note">$first</p>""")
        val opens=mutableListOf<String>()
        ui.setContent { StudyTheme(true) {
            PublicCourseCatalog({}, { opens.add(it) }, load={ PublicCourseIndex(listOf(
                PublicCourse(source,"Notice","","","","",false,"")),emptyList()) },loadDetail={ url ->
                PublicCourseDetails.parse(url,Jsoup.parse("""<main><div class="container course-layout"><div class="course-main"><header class="course-head"><h1 class="course-head__title">Notice</h1></header></div><aside class="course-aside"><div class="price-card"><span class="price-card__final">৳৮৭০</span><div class="enroll">${field.get()}</div></div></aside></div></main>""",url))
            })
        } }
        fun await(tag:String)=ui.waitUntil(15000){ ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
        await("public-course-search"); ui.onNodeWithText("View details").performClick(); await("public-course-detail")
        ui.onNodeWithTag("public-course-detail").performScrollToNode(hasTestTag("course-payment-notice"))
        ui.onNodeWithTag("course-payment-notice").assertTextEquals(first)
            .assert(SemanticsMatcher.keyNotDefined(androidx.compose.ui.semantics.SemanticsActions.OnClick))
        ui.runOnIdle { field.set(""); assertTrue(opens.isEmpty()) }
        ui.onNodeWithContentDescription("Refresh").performClick()
        await("public-course-detail")
        ui.onNodeWithTag("public-course-detail").performScrollToNode(hasText("Published price"))
        ui.onNodeWithTag("course-payment-notice").assertDoesNotExist()
        ui.onNodeWithText("৳৮৭০").assertExists()
        ui.runOnIdle { assertTrue(opens.isEmpty()) }
    }
}
