package dev.mh.seerahpori

import android.os.Bundle
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.text.NumberFormat
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class CampaignCountDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun n(tag:String)=ui.onNodeWithTag(tag)
    private fun await(tag:String)=ui.waitUntil(45000) { ui.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
    private fun back()=ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
    private fun check(slug:String) {
        val path="/scholarship/course/"+slug
        val index=PublicDiscovery.fetch(Site.SCHOLARSHIP)
        val row=index.select("li.sch-card").single { it.select("a.sch-card__cta").single().attr("href")==path }
        val title=row.select(".gift-card__title").single().text()
        // Separate public-source extraction: no product choice, parser, totals or test override.
        val r=Jsoup.connect(Site.ROOT+path).header("Cache-Control","no-cache").followRedirects(false).timeout(15000).execute()
        assertEquals(200,r.statusCode());assertEquals(Site.ROOT+path,r.url().toString())
        val d=r.parse();assertEquals(path,d.select("link[rel=canonical]").single().attr("href"))
        fun number(s:String):Long=s.trim().removePrefix("৳").removeSuffix(" জন").replace(",","").map { ch->
            require(ch.isDigit());ch.digitToInt().toString()
        }.joinToString("").toLong()
        val buttons=d.select("#give .pkg-list > button")
        val examples=buttons.associate { b-> number(b.select(".pkg__people").single().text()).toInt() to number(b.select(".pkg__price").single().text()) }
        assertEquals(listOf(1,5,10,25,50,100),examples.keys.toList())
        val parts=d.select("#give .pkg-sum > div > dd")
        val unit=number(parts[0].text());val publisher=number(parts[2].text())
        assertEquals(1L,number(parts[1].text()));assertEquals(unit,number(parts[3].ownText()))
        await("home-list");n("home-list").performScrollToNode(hasText("Scholarships"));ui.onNodeWithText("Scholarships").performClick()
        await("public-discovery-list");val open="campaign-open-"+slug
        n("public-discovery-list").performScrollToNode(hasTestTag(open))
        val before=n(open).fetchSemanticsNode().boundsInRoot.top
        n(open).performClick();await("campaign-preview")
        n("campaign-preview").performScrollToNode(hasText(title));ui.onNodeWithText(title).assertExists()
        n("sch-estimate-mode-amount").assertDoesNotExist()
        val fmt=NumberFormat.getIntegerInstance(Locale.US)
        for(count in listOf(1,5,100)) {
            if(count!=1) { val tag="campaign-count-"+count;n("campaign-preview").performScrollToNode(hasTestTag(tag));n(tag).performClick() }
            n("campaign-preview").performScrollToNode(hasTestTag("campaign-donor"))
            n("campaign-donor").assertTextEquals("Your share: ৳"+fmt.format(examples.getValue(count)))
            n("campaign-preview").performScrollToNode(hasTestTag("campaign-publisher"))
            n("campaign-publisher").assertTextEquals("Publisher share: ৳"+fmt.format(publisher*count))
        }
        ui.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        back();await("public-discovery-list");n(open).assertIsDisplayed()
        val after=n(open).fetchSemanticsNode().boundsInRoot.top
        assertEquals("Give shelf position after Back",before,after,2f)
        back();await("home-list")
        InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply {
            putString("stream","COUNT_PREVIEW "+slug+" per learner "+unit+"/"+publisher+"; donor 1/5/100 "+listOf(1,5,100).map {examples.getValue(it)}+"; shelf top "+before+" -> "+after+"; Home restored.\n")
        })
    }
    @Test fun seerahFromGuestHome()=check("seerah-shikkha")
    @Test fun quranFromGuestHome()=check("quran-shikhi")
}
