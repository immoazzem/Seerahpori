package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.*

/** The same real Shell entry points on host and emulator. Fixtures are synthetic metadata only. */
internal fun ComposeContentTestRule.checkPublicBundleBookJourney(systemBack:()->Unit) {
    val bundle=PublicCampaign.BUNDLE
    val f=PublicBookMetadataFixture
    val removed=Site.BOOKS+"/no-longer-listed"
    val other=Site.CATALOG+"/other-course"
    val unsupported=Site.CATALOG+"/included-course"
    val relisted=AtomicBoolean(false)
    val detailsRead=CopyOnWriteArrayList<String>()
    val external=CopyOnWriteArrayList<String>()
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.add(it)},{},{_,_->},{},
            loadPublicCourseList={ url -> check(url==Site.CATALOG); PublicCourseIndex(listOf(
                PublicCourse(bundle,"Quran study bundle","","","","",true,""),
                PublicCourse(other,"An unrelated course","","","","",false,"")),emptyList()) },
            loadPublicCourseDetail={ url -> check(url==bundle); PublicCourseDetail(url,"Quran study bundle",true,
                included=(1..7).map { BundleEntry("Other bundle item "+it,"","",null) }+listOf(
                    BundleEntry("Listed on bundle","","",f.url), BundleEntry("Unlisted on shelf","","",removed),
                    BundleEntry("An included course","","",unsupported))) },
            loadPublicBookList={ url -> check(url==Site.BOOKS); PublicBookShelf(PublicBooks.list(f.shelf())+
                if(relisted.get()) listOf(PublicBook(removed,"Relisted public book","",emptyList(),"","","")) else emptyList(),null) },
            loadPublicBookDetail={ url -> detailsRead.add(url)
                when(url) {
                    f.url -> PublicBooks.detail(url,f.detail())
                    removed -> { check(relisted.get()); PublicBooks.detail(f.url,f.detail()).copy(url=removed,title="Relisted public book") }
                    else -> error("Unexpected public detail")
                }
            })
    } }
    fun tag(s:String)=onNodeWithTag(s)
    fun waitTag(s:String)=waitUntil(15000){onAllNodesWithTag(s).fetchSemanticsNodes().isNotEmpty()}
    fun waitText(s:String)=waitUntil(15000){onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty()}
    fun select(url:String) {
        waitTag("public-course-detail")
        val id="included-item:"+url
        tag("public-course-detail").performScrollToNode(hasTestTag(id))
        tag(id).performClick()
    }
    fun back()=onNodeWithContentDescription("Back").performClick()
    tag("home-list").performScrollToNode(hasText("All courses"))
    onNodeWithText("All courses").performClick(); waitTag("public-course-search")
    tag("public-course-search").performTextInput("Quran")
    onNodeWithText("An unrelated course").assertDoesNotExist()
    onNodeWithText("View details").performClick(); select(f.url)
    waitText(f.title); tag("public-book-detail").assertIsDisplayed()
    runOnIdle { assertEquals(listOf(f.url),detailsRead.toList()); assertTrue(external.isEmpty()) }
    runOnIdle { systemBack() }; waitTag("public-course-detail")
    // Do not scroll: the learner returns to the same place among the included books.
    tag("included-item:"+f.url).assertIsDisplayed()
    select(removed); waitText("This book is no longer listed")
    runOnIdle { assertEquals(listOf(f.url),detailsRead.toList()); assertTrue(external.isEmpty()) }
    onNodeWithTag("bundle-official-fallback").performClick()
    runOnIdle { assertEquals(listOf(removed),external.toList()) }
    relisted.set(true)
    onNodeWithContentDescription("Refresh").performClick(); waitText("Relisted public book")
    runOnIdle { assertEquals(listOf(f.url,removed),detailsRead.toList()) }
    back(); select(unsupported)
    runOnIdle { assertEquals(listOf(removed,unsupported),external.toList()) }
    back(); waitTag("public-course-search")
    tag("public-course-search").assertTextContains("Quran")
    onNodeWithText("An unrelated course").assertDoesNotExist()
    back(); waitTag("home-list")
}
