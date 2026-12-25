package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.time.Instant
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
class PublicCampaignScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val calls=mutableListOf<String>()
    private fun tag(s:String)=ui.onNodeWithTag(s)
    private fun await(s:String)=ui.waitUntil(10000) { ui.onAllNodesWithTag(s).fetchSemanticsNodes().isNotEmpty() }
    private fun data(end:Instant?)=CampaignInfo("Campaign title","Only public information",listOf("Guided"),
        listOf("Sample e-book"),null,true,end,CampaignPrice("৳123","৳450","Campaign savings"),Instant.now())

    @Test fun displayedBundleEntersANativeCampaignAndBackReturnsToTheSameBundle() {
        val b=PublicCampaign.BUNDLE
        ui.setContent { StudyTheme(true) {
            PublicCourseCatalog({}, { calls.add(it) },
                { PublicCourseIndex(listOf(PublicCourse(b,"Separate bundle","","৳333","","",true,"2 resources")),emptyList()) },
                { PublicCourseDetail(b,"Separate bundle",true,price="৳333",
                    included=listOf(BundleEntry("Related campaign","","",PublicCampaign.URL))) },
                { data(Instant.now().plusSeconds(86400)) })
        } }
        await("public-course-list"); ui.onNodeWithText("View details").performClick()
        await("public-course-detail"); tag("public-course-detail").performScrollToNode(hasTestTag("view-campaign"))
        tag("view-campaign").performClick()
        await("campaign-list"); tag("campaign-list").performScrollToNode(hasTestTag("campaign-live-price"))
        ui.onNodeWithText("৳123").assertIsDisplayed(); ui.onNodeWithText("৳333").assertDoesNotExist()
        ui.runOnIdle { assertTrue(calls.isEmpty()) }
        ui.onNodeWithContentDescription("Back").performClick()
        await("public-course-detail"); ui.onNodeWithText("Separate bundle").assertExists()
    }

    @Test fun relatedBundleCanOpenItsDistinctCampaignAndBackReturnsToTheOriginatingCourse() {
        val course=Site.CATALOG+"/example-course"
        val bundle=PublicCampaign.BUNDLE
        ui.setContent { StudyTheme(true) {
            PublicCourseCatalog({}, { calls.add(it) },{
                PublicCourseIndex(listOf(PublicCourse(course,"Origin course","","","","",false,""),
                    PublicCourse(bundle,"A bundle","","","","",true,"")),emptyList())
            },{ u -> when(u) {
                course -> PublicCourseDetail(course,"Origin course",false,relatedBundle=bundle)
                bundle -> PublicCourseDetail(bundle,"A bundle",true,price="৳333",
                    included=listOf(BundleEntry("Campaign information","","",PublicCampaign.URL)))
                else -> error("Unexpected detail")
            } },{ data(Instant.now().plusSeconds(86400)) })
        } }
        await("public-course-search"); tag("public-course-search").performTextInput("Origin")
        ui.onNodeWithText("View details").performClick(); await("public-course-detail")
        val route=hasText("View bundle details") or hasText("Official bundle ↗")
        tag("public-course-detail").performScrollToNode(route); ui.onNode(route).performClick()
        ui.waitUntil(12000) { ui.onAllNodesWithText("A bundle").fetchSemanticsNodes().isNotEmpty() }
        tag("public-course-detail").performScrollToNode(hasTestTag("view-campaign"))
        tag("view-campaign").performClick(); await("campaign-list")
        tag("campaign-list").performScrollToNode(hasTestTag("campaign-live-price"))
        ui.onNodeWithText("৳123").assertIsDisplayed(); ui.onNodeWithText("৳333").assertDoesNotExist()
        ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }; await("public-course-detail")
        ui.onNodeWithText("A bundle").assertIsDisplayed()
        ui.onNodeWithContentDescription("Back").performClick(); await("public-course-detail")
        ui.onNode(route).assertIsDisplayed()
        ui.onNodeWithContentDescription("Back").performClick(); await("public-course-search")
        tag("public-course-search").assertTextContains("Origin")
        ui.runOnIdle { assertTrue(calls.isEmpty()) }
    }

    @Test fun expiredOfferDoesNotDisplayStaleAmountOrVerifyCouponsAndOfficialHandoffIsExplicit() {
        ui.setContent { StudyTheme(true) {
            PublicCampaignPage({}, {calls.add(it)}) { data(Instant.now().minusSeconds(60)) }
        } }
        await("campaign-list"); tag("campaign-list").performScrollToNode(hasTestTag("campaign-expired"))
        tag("campaign-expired").assertIsDisplayed()
        tag("campaign-live-price").assertDoesNotExist(); ui.onNodeWithText("৳123").assertDoesNotExist()
        ui.onNodeWithText("Coupon codes can only be checked on the official page.").assertDoesNotExist()
        ui.runOnIdle { assertTrue(calls.isEmpty()) }
        tag("campaign-official").performClick()
        ui.runOnIdle { assertEquals(listOf(PublicCampaign.URL),calls) }
    }
}
