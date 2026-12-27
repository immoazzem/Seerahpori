package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScholarshipReceiveWithdrawalDeviceTest : ScholarshipReceiveFixture() {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun removedPublicListingClearsTheGuideAndNeverReadsItsOldDestinationAgain() {
        val withdrawn=AtomicBoolean(false)
        val detailReads=AtomicInteger()
        ui.setContent { StudyTheme(true) { ScholarshipApplicationGuidePage(choice,{}) { c ->
            ScholarshipApplications.load(c,{ catalog(if(withdrawn.get()) card("/scholarship/apply/course/replaced") else card(path)) },
                { link -> detailReads.incrementAndGet();detail(link) })
        } } }
        ui.waitUntil(18000){ui.onAllNodesWithTag("sch-apply-body").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithTag("sch-apply-body").performScrollToNode(hasTestTag("sch-apply-districts"))
        ui.onNodeWithTag("sch-apply-districts").performScrollTo().performClick()
        ui.onNodeWithTag("sch-apply-body").performScrollToNode(hasText("South"))
        ui.onNodeWithText("South").assertIsDisplayed()
        withdrawn.set(true)
        ui.onNodeWithContentDescription("Refresh guide").performClick()
        ui.waitUntil(18000){ ui.onAllNodesWithText("Couldn’t load this page").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithTag("sch-apply-body").assertDoesNotExist();ui.onNodeWithText("South").assertDoesNotExist()
        ui.onNodeWithTag("sch-apply-back").assertHasClickAction();ui.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        ui.runOnIdle { assertEquals("No second request to withdrawn page",1,detailReads.get()) }
    }
}
