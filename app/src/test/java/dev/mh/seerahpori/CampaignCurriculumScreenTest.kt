package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.time.Instant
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
class CampaignCurriculumScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private fun await(tag:String)=ui.waitUntil(10000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}

    @Test fun curriculumIsReadableEvenWithoutAnyAuthorizedPreviewAndBackReturnsToTheOffer() {
        val markup="""<head><link rel="canonical" href="/lp/quran-shikhi"></head><main>
          <section class="lp-hero"><h1 class="lp-hero__title">Course promotion</h1><p class="lp-hero__highlight">About</p></section>
          <section class="course-block curriculum-card" aria-labelledby="lp-curriculum">
          <h2 class="course-block__title" id="lp-curriculum">কোর্স কারিকুলাম</h2><div class="curriculum">
          <details class="curriculum__module"><summary class="curriculum__head"><span class="curriculum__info"><span class="curriculum__label">মডিউল ১</span><span class="curriculum__title">Module title</span><span class="curriculum__meta">১টি ক্লাস</span></span></summary>
          <ol class="curriculum__lessons"><li class="curriculum__lesson is-free"><span class="curriculum__lesson-body"><span class="curriculum__lesson-no">ক্লাস ১.১</span>
          <span class="curriculum__lesson-title">Publisher sample</span></span></li></ol></details></div></section></main>"""
        val calls=mutableListOf<String>()
        ui.setContent { StudyTheme(true) {
            PublicCampaignPage({}, { calls.add(it) }) { PublicCampaign.parse(Jsoup.parse(markup,PublicCampaign.URL),Instant.now()) }
        } }
        await("campaign-list")
        ui.onNodeWithTag("campaign-list").performScrollToNode(hasTestTag("campaign-curriculum-open"))
        ui.onNodeWithTag("campaign-curriculum-open").performClick()
        await("campaign-curriculum-search")
        ui.onNodeWithTag("campaign-curriculum-search").performTextInput("1.1")
        ui.onNodeWithText("Publisher sample").assertIsDisplayed()
        ui.onAllNodesWithText("Open free lesson").assertCountEquals(0)
        ui.runOnIdle { assertTrue(calls.isEmpty()); ui.activity.onBackPressedDispatcher.onBackPressed() }
        await("campaign-list")
        ui.onNodeWithTag("campaign-curriculum-search").assertDoesNotExist()
    }
}
