package dev.mh.seerahpori

import android.os.Bundle
import android.view.KeyEvent
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/** Exactly the public learning-method/vision catalog links; no embedded frame or external intent. */
@RunWith(AndroidJUnit4::class)
class LearningSectionCatalogDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun bothPublishedLinksOpenNativeCatalogAndBackRestoresTheirReadingPosition() {
        val doc=Jsoup.connect(PublicHelp.ROOT).followRedirects(false).timeout(18000).get()
        val inst=InstrumentationRegistry.getInstrumentation()
        fun published(selector:String):String {
            val a=doc.select(selector).single()
            assertEquals("Public oracle no longer offers this exact catalog destination",Site.CATALOG,a.absUrl("href"))
            return a.text().also { assertTrue("Public catalog link lacks a title",it.isNotBlank()) }
        }
        val method=published("main section.intro div.intro__text > a.intro__cta[href]")
        val vision=published("main section.vision div.vision__inner > a.vision__cta[href]")
        fun await(tag:String)=ui.waitUntil(35000) { ui.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
        fun relativeY(tag:String)=ui.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.top-
            ui.onNodeWithTag("learning-list").fetchSemanticsNode().boundsInRoot.top
        ui.onNodeWithTag("home-list").performScrollToNode(hasTestTag("home-learning"))
        ui.onNodeWithTag("home-learning").performClick();await("learning-list")
        listOf("method" to method,"vision" to vision).forEachIndexed { i,(section,label)->
            val tag="learning-"+section+"-courses"
            ui.onNodeWithTag("learning-list").performScrollToNode(hasTestTag(tag))
            val cta=ui.onNodeWithTag(tag)
            cta.performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction().assertTextContains(label)
            val before=relativeY(tag)
            cta.performTouchInput { click() }
            await("public-course-search");ui.onNodeWithTag("public-course-list").assertIsDisplayed()
            if(i==0) {
                val owner=inst.uiAutomation.rootInActiveWindow?.packageName?.toString()
                assertEquals("Expected app to own Back",inst.targetContext.packageName,owner)
                inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            } else ui.onNodeWithContentDescription("Back").performClick()
            await("learning-list")
            // Do not scroll to manufacture the old position after returning.
            ui.onNodeWithTag(tag).assertIsDisplayed().assertTextContains(label)
            val after=relativeY(tag)
            assertTrue("Guide lost "+section+" position: "+before+" -> "+after,abs(after-before)<=1f)
            inst.sendStatus(2,Bundle().apply { putString("stream","Learning "+section+" catalog: publisher label checked; native search; returned offset "+before+" -> "+after+" px without scrolling.\n") })
        }
        ui.onNodeWithContentDescription("Back").performClick()
        await("home-list")
    }
}
