package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import org.jsoup.Jsoup
import org.junit.Assert.*

/** A process-restored child must not become a back door around a withdrawn shelf link. */
internal fun ComposeContentTestRule.checkGiftCourseDescendantRestore() {
    val url=Site.CATALOG+"/sample"
    val category=Site.CATALOG+"?category=category-a1b2c3"
    val linked=AtomicBoolean(true)
    val read=CopyOnWriteArrayList<String>()
    val ret=CopyOnWriteArrayList<String>()
    val restore=StateRestorationTester(this)
    fun catalog(u:String):PublicCourseIndex {
        require(u==Site.CATALOG || u==category);read.add(u)
        return PublicCourseIndex(listOf(PublicCourse(url,"Sample course","","৳৮০","","",false,"")),
            listOf(PublicCourseFilter(Site.CATALOG,"All",1),PublicCourseFilter(category,"Group",1)))
    }
    restore.setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{ret.add(it)},{},{_,_->},{},
            loadDiscovery={ u ->
                require(u==Site.GIFT);val extra=if(linked.get()) """<a class="gift-offer__more" href="/courses/sample">বিস্তারিত দেখুন</a>""" else ""
                PublicDiscovery.parse(u,Jsoup.parse("""<main><section class="gift-hero"><h1 class="courses-hero__title">Gifts</h1><p class="courses-hero__lead">Read</p></section>
                    <article class="gift-offer"><div class="gift-offer__body"><h3 class="gift-offer__title">Sample course</h3><span class="gift-tag">কোর্স</span>
                    <div class="gift-offer__foot"><span class="gift-price__now">৳১০</span>$extra</div></div></article></main>""",u))
            },loadPublicCourseList=::catalog,loadPublicCourseDetail={ u ->
                require(u==url);read.add(u)
                PublicCourseDetail(u,"Sample course",false,headerCategory=PublicCourseCategoryLink(category,"Group"))
            })
    } }
    fun tag(t:String)=onNodeWithTag(t)
    fun exists(t:String)=onAllNodesWithTag(t).fetchSemanticsNodes().isNotEmpty()
    fun await(t:String)=waitUntil(18000) { exists(t) }
    tag("home-list").performScrollToNode(hasText("Gifts"));onNodeWithText("Gifts").performClick();await("public-discovery-list")
    tag("public-discovery-list").performScrollToNode(hasTestTag("gift-course-open-sample"));tag("gift-course-open-sample").performClick()
    await("course-header-category");tag("course-header-category").performClick();await("public-course-search")
    tag("course-filter-category-a1b2c3").assertIsSelected()
    val before=read.toList()
    linked.set(false);restore.emulateSavedInstanceStateRestore()
    waitUntil(18000) { exists("gift-course-unavailable") || (read.size>before.size && exists("public-course-search")) }
    tag("gift-course-unavailable").assertExists()
    tag("public-course-search").assertDoesNotExist()
    runOnIdle { assertEquals("A withdrawn gift was not permission to replay its category reads",before,read.toList());assertTrue(ret.isEmpty()) }
    linked.set(true);onNodeWithContentDescription("Refresh").performClick();await("course-header-category")
    onNodeWithContentDescription("Back").performClick();await("public-discovery-list")
}
