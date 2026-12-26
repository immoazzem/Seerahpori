package dev.mh.seerahpori

import android.os.Bundle
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONTokener
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CampaignBookDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    @Test fun openTwoPublishedBookDialogsFromTheGuestCampaignAndReturnToTheSameRow() {
        val official=Jsoup.connect(PublicCampaign.URL).followRedirects(false).timeout(18000).get()
        val section=official.select("main section.lp-ebooks").single()
        val titles=section.select("ul.lp-ebooks__grid > li.lp-ebook:not(.lp-ebook--more) > button[aria-haspopup=dialog] > .lp-ebook__title").eachText()
        // Independent oracle for the public dialog props. Never execute script, follow an asset,
        // open a book or print a raw response. Ambiguous or changed structures fail the live test.
        val stream=official.select("script:not([src])").asSequence().map { it.data() }
            .filter { it.startsWith("self.__next_f.push([1,") && it.endsWith(")") }
            .joinToString("") { JSONArray(it.substringAfter("push(").dropLast(1)).getString(1) }
        val group=stream.lineSequence().single { it.contains("\"className\":\"container lp-narrow lp-books\"") && it.contains("\"books\":[") }
        val array=JSONTokener(group.substringAfter("\"books\":")).nextValue() as JSONArray
        val books=(0 until array.length()).map { array.getJSONObject(it) }
        assertEquals(titles,books.map { it.getString("title") });assertEquals(titles.size,titles.distinct().size)
        assertTrue(titles.size>3)
        val measured=ArrayList<String>()
        val sample=listOf(books.first { !it.isNull("pageCount") && it.getJSONArray("contents").length()>1 },books.last()).distinct()
        assertEquals(2,sample.size)
        fun waitFor(tag:String)=ui.waitUntil(35000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()}
        fun jump(list:String,match:SemanticsMatcher)=ui.onNodeWithTag(list).performScrollToNode(match)
        fun back()=ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"));ui.onNodeWithText("All courses").performClick()
        waitFor("public-course-search")
        val query="কমপ্লিট লার্নিং বান্ডেল"
        ui.onNodeWithTag("public-course-search").performTextInput(query)
        jump("public-course-list",hasText("View details"));ui.onNodeWithText("View details").performClick()
        waitFor("public-course-detail");jump("public-course-detail",hasTestTag("view-campaign"))
        ui.onNodeWithTag("view-campaign").performClick();waitFor("campaign-list")
        for(title in titles) {
            val tag="campaign-book:"+title
            jump("campaign-list",hasTestTag(tag));ui.onNodeWithTag(tag).assertHasClickAction()
        }
        for((i,book) in sample.withIndex()) {
            val name=book.getString("title");val row="campaign-book:"+name
            jump("campaign-list",hasTestTag(row));ui.onNodeWithTag(row).performClick()
            waitFor("campaign-book-detail")
            ui.onNodeWithTag("campaign-book-title").assertTextEquals(name)
            for(field in listOf("author","publisher","language")) {
                val tag="campaign-book-"+field
                jump("campaign-book-detail",hasTestTag(tag));ui.onNodeWithTag(tag).assertTextContains(book.getString(field),substring=true)
            }
            if(!book.isNull("pageCount")) ui.onNodeWithTag("campaign-book-pages").assertTextContains(book.getInt("pageCount").toString(),substring=true)
            else ui.onNodeWithTag("campaign-book-pages").assertDoesNotExist()
            fun checkText(value:String) { jump("campaign-book-detail",hasText(value));ui.onNodeWithText(value).assertExists() }
            if(!book.isNull("subtitle")) checkText(book.getString("subtitle"))
            checkText(book.getString("description"))
            val highlights=book.getJSONArray("highlights"); checkText(highlights.getString(highlights.length()-1))
            val contents=book.getJSONArray("contents");val last=contents.getString(contents.length()-1)
            jump("campaign-book-detail",hasText(last,substring=true));ui.onNodeWithText(last,substring=true).assertExists()
            checkText(book.getString("authorBio"))
            measured.add("pages="+(if(book.isNull("pageCount"))"unpublished" else book.getInt("pageCount").toString())+", highlights="+highlights.length()+", contents="+contents.length())
            if(i==0) back() else ui.onNodeWithContentDescription("Back to campaign").performClick()
            waitFor("campaign-list");ui.onNodeWithTag(row).assertIsDisplayed()
        }
        back();waitFor("public-course-detail");back();waitFor("public-course-search")
        ui.onNodeWithTag("public-course-search").assertTextContains(query)
        InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply { putString("stream",
            "Campaign books: "+titles.size+" independently matched native dialog actions; 2 dialogs inspected: "+measured.joinToString("; ")+". System/visible Back kept each originating row, bundle and search. No checkout or book opened.\n") })
    }
}

