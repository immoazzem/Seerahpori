package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicReference
import org.jsoup.Jsoup
import org.junit.Assert.*

/** Public, synthetic pages with independently changing gift links, course catalog and course response. */
internal fun ComposeContentTestRule.checkGiftCourseWithdrawal() {
    val url=Site.CATALOG+"/sample"
    val state=AtomicReference("listed")
    val reads=CopyOnWriteArrayList<String>()
    val external=CopyOnWriteArrayList<String>()
    fun giftPage():DiscoveryInfo {
        val anchor=if(state.get()=="withdrawn") "" else """<a class="gift-offer__more" href="/courses/sample">বিস্তারিত দেখুন</a>"""
        val page=Jsoup.parse("""<main><section class="gift-hero"><h1 class="courses-hero__title">Gift shelf</h1><p class="courses-hero__lead">Choose</p></section>
            <article class="gift-offer"><div class="gift-offer__body"><span class="gift-tag">কোর্স</span><h3 class="gift-offer__title">Sample course</h3>
            <div class="gift-offer__foot"><div class="gift-price"><b class="gift-price__now">৳১০</b></div>$anchor</div></div></article></main>""",Site.GIFT)
        return PublicDiscovery.parse(Site.GIFT,page)
    }
    val restore=StateRestorationTester(this)
    restore.setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.add(it)},{},{_,_->},{},
            loadDiscovery={ require(it==Site.GIFT);giftPage() },loadPublicCourseList={ u ->
                require(u==Site.CATALOG)
                val card=PublicCourse(url,if(state.get()=="renamed") "New title" else "Sample course","","৳৮০","","",false,"")
                PublicCourseIndex(if(state.get()=="unlisted") emptyList() else listOf(card),emptyList())
            },loadPublicCourseDetail={ u ->
                require(u==url);reads.add(u)
                PublicCourseDetail(u,if(state.get()=="wrong-detail") "A different course" else "Sample course",false,price="৳৮০")
            })
    } }
    fun tag(s:String)=onNodeWithTag(s)
    fun await(s:String)=waitUntil(18000){onAllNodesWithTag(s).fetchSemanticsNodes().isNotEmpty()}
    fun refresh()=onNodeWithContentDescription("Refresh").performClick()
    tag("home-list").performScrollToNode(hasText("Gifts"));onNodeWithText("Gifts").performClick()
    await("public-discovery-list")
    tag("public-discovery-list").performScrollToNode(hasTestTag("gift-course-open-sample"))
    tag("gift-course-open-sample").performClick();await("public-course-detail")
    tag("public-course-detail").performScrollToNode(hasText("৳৮০"));onNodeWithText("৳১০").assertDoesNotExist()
    for(mode in listOf("withdrawn","unlisted","renamed","wrong-detail")) {
        val before=reads.size
        state.set(mode)
        if(mode=="withdrawn") restore.emulateSavedInstanceStateRestore() else refresh()
        await("gift-course-unavailable")
        tag("public-course-detail").assertDoesNotExist()
        onNodeWithText("A different course").assertDoesNotExist()
        runOnIdle { assertEquals(if(mode=="wrong-detail") before+1 else before,reads.size);assertTrue(external.isEmpty()) }
        state.set("listed");refresh();await("public-course-detail")
        runOnIdle { assertEquals(if(mode=="wrong-detail") before+2 else before+1,reads.size) }
    }
    onNodeWithContentDescription("Back").performClick();await("public-discovery-list")
    tag("public-discovery-list").performScrollToNode(hasTestTag("gift-course-open-sample"))
    tag("gift-course-open-sample").assertIsEnabled()
    runOnIdle { assertEquals(6,reads.size);assertEquals(setOf(url),reads.toSet());assertTrue(external.isEmpty()) }
}
