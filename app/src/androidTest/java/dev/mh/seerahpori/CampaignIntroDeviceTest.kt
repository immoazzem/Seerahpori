package dev.mh.seerahpori

import android.os.Bundle
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CampaignIntroDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun campaignIntroDecodesSeparatelyFromFreeClassAndBackRestoresSearch() {
        fun await(tag:String)=ui.waitUntil(35000){ui.activityRule.scenario.instructorFrame(tag)}
        fun jump(list:String,matcher:SemanticsMatcher)=ui.onNodeWithTag(list).performScrollToNode(matcher)
        fun gotoText(list:String,text:String) {jump(list,hasText(text));ui.onNodeWithText(text).assertExists()}
        fun back()=ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        val query="কমপ্লিট লার্নিং বান্ডেল"
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"));ui.onNodeWithText("All courses").performClick()
        await("public-course-search");ui.onNodeWithTag("public-course-search").performTextInput(query)
        jump("public-course-list",hasText("View details"));ui.onNodeWithText("View details").performClick()
        await("public-course-detail");jump("public-course-detail",hasTestTag("view-campaign"));ui.onNodeWithTag("view-campaign").performClick();await("campaign-list")
        jump("campaign-list",hasTestTag("campaign-preview"));ui.onNodeWithTag("campaign-preview").assertHasClickAction()
        jump("campaign-list",hasTestTag("campaign-intro"));ui.onNodeWithTag("campaign-intro").performClick()
        ui.onNodeWithTag("course-intro-native-surface").assertDoesNotExist()
        ui.onNodeWithTag("course-intro-play").performClick()
        ui.waitUntil(80000){ui.onAllNodesWithTag("course-intro-playing").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithTag("course-intro-close").performClick();await("campaign-list")
        ui.onNodeWithTag("course-intro-native-surface").assertDoesNotExist()
        back();await("public-course-detail");back();await("public-course-search")
        ui.onNodeWithTag("public-course-search").assertTextContains(query)
    }
}
