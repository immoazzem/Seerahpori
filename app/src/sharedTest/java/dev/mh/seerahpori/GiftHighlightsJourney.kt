package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.jsoup.Jsoup
import org.junit.Assert.*

/** Guest Home and the real shelf Compose route; only the public response is controlled. */
internal fun ComposeContentTestRule.checkGiftHighlightsReplacement() {
    val state=AtomicReference("listed")
    val reads=AtomicInteger()
    val external=AtomicInteger()
    fun card(slug:String,title:String,list:String):String =
        """<li><article class="gift-offer"><div class="gift-offer__body"><span class="gift-tag">কোর্স</span>
        <h3 class="gift-offer__title">$title</h3>$list<div class="gift-offer__foot">
        <span class="gift-price__now">৳১০</span><a class="gift-offer__more" href="/courses/$slug">বিস্তারিত দেখুন</a>
        </div></div></article></li>"""
    fun points(content:String) = "<ul class='gift-points'><li>$content</li></ul>"
    fun load():DiscoveryInfo {
        val mode=state.get()
        val a=card("first","First",when(mode) { "withdrawn" -> ""; "restored" -> points("New first topic")
            else -> points("Original first topic") })
        val b=card(if(mode=="ambiguous") "first" else "second","Second",points("Second topic"))
        val doc=Jsoup.parse("""<main><section class="gift-hero"><h1 class="courses-hero__title">Gift shelf</h1>
            <p class="courses-hero__lead">Choose a course</p></section><div class="gift-wrap"><ul class="gift-grid">
            $a$b</ul></div></main>""",if(mode=="different") Site.GIFT+"?wrong" else Site.GIFT)
        return PublicDiscovery.parse(Site.GIFT,doc).also { reads.incrementAndGet() }
    }
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.incrementAndGet()},{},{_,_->},{},
            loadDiscovery={ require(it==Site.GIFT);load() })
    } }
    fun n(tag:String)=onNodeWithTag(tag)
    fun awaitRead(count:Int)=waitUntil(18000) {
        onAllNodesWithTag("public-discovery-list").fetchSemanticsNodes(atLeastOneRootRequired=false).size==1 &&
            reads.get()==count
    }
    fun scroll(tag:String)=n("public-discovery-list").performScrollToNode(hasTestTag(tag))
    fun refresh(mode:String,count:Int) {
        state.set(mode)
        onNodeWithContentDescription("Refresh").assertIsDisplayed().performClick()
        awaitRead(count)
    }
    val a="gift-topics-toggle-first";val b="gift-topics-toggle-second"
    val first="gift-topic-first-0"; val second="gift-topic-second-0"
    n("home-list").performScrollToNode(hasText("Gifts"));onNodeWithText("Gifts").performClick()
    awaitRead(1);scroll(a);n(a).performClick();n(first).assertTextEquals("Original first topic")
    scroll(b);n(b).performClick();n(second).assertTextEquals("Second topic")
    scroll(a);n(first).assertDoesNotExist();n(a).performClick();n(first).assertTextEquals("Original first topic")
    refresh("withdrawn",2)
    scroll("gift-course-open-first");n(a).assertDoesNotExist();n(first).assertDoesNotExist()
    n("gift-course-open-first").assertIsEnabled()
    scroll(b);n(b).performClick();n(second).assertTextEquals("Second topic")
    refresh("ambiguous",3)
    n("public-discovery-list").performScrollToNode(hasText("First"));n(a).assertDoesNotExist()
    n("public-discovery-list").performScrollToNode(hasText("Second"));n(b).assertDoesNotExist()
    refresh("different",4)
    n("public-discovery-list").performScrollToNode(hasText("First"));n(a).assertDoesNotExist()
    n("public-discovery-list").performScrollToNode(hasText("Second"));n(b).assertDoesNotExist()
    refresh("restored",5)
    scroll(a);n(first).assertDoesNotExist();n(a).performClick();n(first).assertTextEquals("New first topic")
    onNodeWithText("Original first topic").assertDoesNotExist()
    runOnIdle { assertEquals(0,external.get());assertEquals(5,reads.get()) }
}
