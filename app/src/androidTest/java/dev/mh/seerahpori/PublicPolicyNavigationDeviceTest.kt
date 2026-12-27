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
class PublicPolicyNavigationDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun guestCanComparePublishedPoliciesWithoutLosingEitherReadingPosition() {
        val ids=listOf("privacy","terms","refund")
        data class Page(val title:String,val mark:String,val tabs:List<String>)
        val pages=ids.associateWith { slug ->
            val page=PublicServices.fetch(Site.ROOT+"/"+slug)
            val article=page.select("main.legal > .legal__wrap > article.legal__doc").single()
            val nav=page.select("main.legal > .legal__wrap > nav.legal__tabs").single()
            assertEquals("/"+slug,page.select("head link[rel=canonical]").single().attr("href"))
            assertEquals("/"+slug,nav.select("a[aria-current=page]").single().attr("href"))
            assertEquals(ids.map { "/"+it },nav.select("a[href]").map { it.attr("href") })
            Page(article.select("h1").single().text(),article.select(".legal__section > h2")[2].text(),
                nav.select("a[href]").map { it.text() })
        }
        fun tab(slug:String)=ui.onNodeWithTag("policy-tab-"+slug)
        fun nativePage(slug:String) {
            ui.waitUntil(35000) { ui.onAllNodes(hasTestTag("policy-tab-"+slug) and isSelected()).fetchSemanticsNodes().isNotEmpty() }
            val p=pages.getValue(slug)
            for((i,id) in ids.withIndex()) tab(id).assertTextEquals(p.tabs[i])
            tab(slug).assertIsSelected()
        }
        fun mark(slug:String):Float {
            ui.onNodeWithTag("public-policy").performScrollToIndex(3)
            val text=ui.onNodeWithText(pages.getValue(slug).mark)
            text.assertIsDisplayed()
            return text.fetchSemanticsNode().boundsInRoot.top
        }
        fun checkMark(slug:String,position:Float) {
            val text=ui.onNodeWithText(pages.getValue(slug).mark)
            text.assertIsDisplayed()
            val restored=text.fetchSemanticsNode().boundsInRoot.top
            assertTrue("Back moved "+slug+" heading from "+position+" to "+restored,abs(restored-position)<=3f)
            InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply {
                putString("stream","Native "+slug+" return: same visible section at "+position+" → "+restored+" px.\n")
            })
        }
        ui.onNodeWithText("Settings").performClick()
        ui.onNode(hasScrollAction()).performScrollToNode(hasText("Sign in with your phone or email"))
        ui.onNodeWithText("Sign in with your phone or email").assertIsDisplayed()
        ui.onNode(hasScrollAction()).performScrollToNode(hasText("Seerahpori privacy policy"))
        ui.onNodeWithText("Seerahpori privacy policy").performClick()
        nativePage("privacy")
        val privacy=mark("privacy")
        tab("terms").performClick();nativePage("terms")
        ui.onNode(hasText(pages.getValue("terms").title) and hasAnyAncestor(hasTestTag("public-policy"))).assertExists()
        val terms=mark("terms")
        tab("refund").performClick();nativePage("refund")
        ui.onNode(hasText(pages.getValue("refund").title) and hasAnyAncestor(hasTestTag("public-policy"))).assertExists()
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        nativePage("terms");checkMark("terms",terms)
        ui.onNodeWithContentDescription("Back").performClick();nativePage("privacy");checkMark("privacy",privacy)
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithText("App language").assertExists()
        ui.onNodeWithTag("public-services").assertDoesNotExist()
    }
}
