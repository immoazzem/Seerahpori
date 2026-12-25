package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import org.jsoup.Jsoup
import org.junit.Assert.*
import java.util.concurrent.CopyOnWriteArrayList

/** Open the app's Home, not a test-only details screen. Use the same HTML parser as a guest. */
internal fun ComposeContentTestRule.checkCourseReadingFromHome(back:()->Unit) {
    val url=Site.CATALOG+"/reading-course"
    val other=Site.CATALOG+"/short-course"
    val observed=CopyOnWriteArrayList<String>()
    val external=CopyOnWriteArrayList<String>()
    fun card(u:String,title:String)=PublicCourse(u,title,"","","","",false,"")
    val long="word ".repeat(140)+"end of the long paragraph."
    fun body(brief:Boolean)=if(brief) """
        <header class="course-head"><h1 class="course-head__title">Brief course</h1><p class="course-head__desc">Single overview</p></header>
    """ else """
        <header class="course-head"><h1 class="course-head__title">Reading course</h1>
          <p class="course-head__desc">Overview lead</p><p class="course-head__desc">Middle paragraph</p>
          <p class="course-head__desc">$long</p></header>
        <section class="course-block"><ul class="instructors">
          <li class="instructor"><div class="instructor__body"><h3 class="instructor__name">Teacher One</h3>
            <p class="instructor__designation">Role one</p><p class="instructor__bio">First bio.</p></div></li>
          <li class="instructor"><div class="instructor__body"><h3 class="instructor__name">Teacher Two</h3>
            <p class="instructor__bio">Second bio.</p></div></li>
        </ul></section>
    """
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.add(it)},{},{_,_->},{},
            loadPublicCourseList={ u -> check(u==Site.CATALOG); PublicCourseIndex(
                listOf(card(url,"Reading course"),card(other,"Brief course")),emptyList()) },
            loadPublicCourseDetail={ u ->
                observed.add(u); check(u==url || u==other)
                PublicCourseDetails.parse(u, Jsoup.parse("<main><div class='course-main'>"+body(u==other)+"</div></main>"))
            })
    } }
    fun waitTag(tag:String)=waitUntil(15000){onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
    fun findText(s:String)=onNodeWithTag("public-course-detail").performScrollToNode(hasText(s))
    fun open(search:String) {
        waitTag("public-course-search")
        onNodeWithTag("public-course-search").performTextClearance()
        onNodeWithTag("public-course-search").performTextInput(search)
        onNodeWithText("View details").performClick()
        waitTag("public-course-detail")
    }
    onNodeWithTag("home-list").performScrollToNode(hasText("All courses"))
    onNodeWithText("All courses").performClick(); open("Reading")
    onNodeWithText("Overview lead").assertIsDisplayed()
    onNodeWithText("Middle paragraph").assertDoesNotExist()
    findText("Read full overview"); onNodeWithText("Read full overview").performClick()
    findText("Middle paragraph"); onNodeWithText("Middle paragraph").assertExists()
    findText(long); onNodeWithText(long).assertExists()
    findText("Show less"); onNodeWithText("Show less").performClick()
    onNodeWithText("Middle paragraph").assertDoesNotExist()
    findText("About Teacher One"); onNodeWithText("About Teacher One").performClick()
    findText("First bio."); onNodeWithText("First bio.").assertIsDisplayed()
    onNodeWithText("Second bio.").assertDoesNotExist()
    findText("About Teacher Two"); onNodeWithText("About Teacher Two").performClick()
    findText("Second bio."); onNodeWithText("Second bio.").assertIsDisplayed()
    runOnIdle { back() }; open("Brief")
    onNodeWithText("Single overview").assertIsDisplayed()
    onNodeWithText("Read full overview").assertDoesNotExist(); onNodeWithText("First bio.").assertDoesNotExist()
    runOnIdle { back() }; waitTag("public-course-search")
    onNodeWithTag("public-course-search").assertTextContains("Brief")
    runOnIdle { assertEquals(listOf(url,other),observed.toList()); assertTrue(external.isEmpty()) }
}
