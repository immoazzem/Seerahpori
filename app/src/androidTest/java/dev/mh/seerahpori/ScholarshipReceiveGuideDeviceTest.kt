package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.view.KeyEvent
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScholarshipReceiveGuideDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun guestReadsBothCurrentCoursesWithoutProvidingOrSendingPersonalInformation() {
        val source=PublicDiscovery.fetch(Site.SCHOLARSHIP_APPLY)
        val rows=source.select("main .sch-products li.sch-card").map {
            it.select("a.sch-card__cta[href]").single().absUrl("href").substringAfterLast('/') to it.select(".gift-card__title").single().text()
        }
        assertTrue("Need two distinguishable live guest courses",rows.size>=2 && rows.distinctBy { it.first }.size==rows.size)
        fun await(tag:String)=ui.waitUntil(35000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        fun go(tag:String, target:String) {
            ui.onNodeWithTag(tag).performScrollToNode(hasTestTag(target))
            ui.onNodeWithTag(target).performScrollTo().assertIsEnabled().performClick()
        }
        fun see(tag:String, expected:String) {
            ui.onNodeWithTag("sch-apply-body").performScrollToNode(hasTestTag(tag))
            ui.onNodeWithTag(tag).assertTextEquals(expected)
        }
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("Scholarships"))
        ui.onNodeWithText("Scholarships").performClick()
        await("public-discovery-list")
        ui.onNodeWithText("Receive").performClick()
        await("public-discovery-list")
        for((i,row) in rows.take(2).withIndex()) {
            val (slug,title)=row
            ui.onNodeWithTag("public-discovery-list").performScrollToNode(hasText(title))
            go("public-discovery-list","sch-apply-open-"+slug)
            ui.waitUntil(35000) { ui.onAllNodesWithTag("sch-apply-body").fetchSemanticsNodes().isNotEmpty() || ui.onAllNodesWithText("Couldn’t load this page").fetchSemanticsNodes().isNotEmpty() }
            if(ui.onAllNodesWithTag("sch-apply-body").fetchSemanticsNodes().isEmpty()) {
                // Diagnostic only: never turn a failed real UI attempt into a pass.
                val choice=PublicDiscovery.load(Site.SCHOLARSHIP_APPLY).cards.mapNotNull { it.application }.single { it.url.endsWith("/"+slug) }
                ScholarshipApplications.load(choice)
                fail("Native guide failed although a separate anonymous diagnostic read succeeded")
            }
            see("sch-apply-course",title)
            listOf("ব্যক্তিগত তথ্য","শিক্ষাগত তথ্য","সীরাহ ও সীরাহ পড়ি","সম্মতি").forEachIndexed { n,s -> see("sch-apply-step-"+n,s) }
            listOf("পূর্ণ নাম","মোবাইল নম্বর","ইমেইল","হোয়াটসঅ্যাপ নম্বর","জেলা").forEachIndexed { n,s -> see("sch-apply-field-"+n,s) }
            // Choosing the same number only changes this read-only checklist; there are no text fields.
            go("sch-apply-body","sch-apply-same-number")
            ui.onNodeWithTag("sch-apply-field-3").assertDoesNotExist()
            go("sch-apply-body","sch-apply-same-number");see("sch-apply-field-3","হোয়াটসঅ্যাপ নম্বর")
            go("sch-apply-body","sch-apply-districts")
            ui.onNodeWithTag("sch-apply-body").performScrollToNode(hasText("নোয়াখালী",substring=true,ignoreCase=true).or(hasText("নোয়াখালী",substring=true,ignoreCase=true)))
            ui.onAllNodes(hasSetTextAction()).assertCountEquals(0)
            ui.onNodeWithTag("sch-apply-body").performScrollToNode(hasTestTag("sch-apply-award"))
            ui.onNodeWithTag("sch-apply-award").assertTextContains("SMS",substring=true)
            ui.onNodeWithTag("sch-apply-award").assertTextContains("১০০%",substring=true)
            ui.onNodeWithContentDescription("Refresh guide").performClick()
            await("sch-apply-body");see("sch-apply-course",title)
            if(i==0) InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            else ui.onNodeWithTag("sch-apply-back").performClick()
            await("public-discovery-list")
            ui.onNodeWithTag("public-discovery-list").performScrollToNode(hasTestTag("sch-apply-open-"+slug))
            InstrumentationRegistry.getInstrumentation().sendStatus(2,android.os.Bundle().apply {
                putString("stream","Receive → native guide ($slug): four published stages, first-step labels, same/separate WhatsApp, district list and award disclosure; refresh and Back to Receive. No personal data entered or submitted.\n")
            })
        }
        ui.onNodeWithText("Give").performClick();await("public-discovery-list")
        ui.onNodeWithTag("public-discovery-list").performScrollToNode(hasTestTag("sch-estimate-open-"+rows.first().first))
        ui.onNodeWithTag("sch-apply-open-"+rows.first().first).assertDoesNotExist()
    }
}
