package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicReference
import org.jsoup.Jsoup
import org.junit.Assert.*

/** These are invented anonymous catalog cards and public course HTML. No lesson or account
 * endpoint is available. Exercise the actual Home, guide, Details control, refresh and return. */
internal fun ComposeContentTestRule.checkGuideCourseWithdrawal() {
    val ui=this
    val course=Site.CATALOG+"/quran-shikhi"
    val other=Site.CATALOG+"/seerah-shikkha"
    val mode=AtomicReference("listed")
    val reads=CopyOnWriteArrayList<String>()
    val outside=CopyOnWriteArrayList<String>()
    val restoration=StateRestorationTester(ui)
    fun row(url:String)=PublicCourse(url,"Catalog "+url.substringAfterLast('/'),"","","","",false,"")
    restoration.setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{}, { outside.add(it) },{},{_,_->},{},
            loadPublicCourseList={ url ->
                check(url==Site.CATALOG); reads.add(url)
                PublicCourseIndex(if(mode.get()=="withdrawn") listOf(row(other)) else listOf(row(other),row(course)),emptyList())
            },loadPublicCourseDetail={ url ->
                check(url==course); reads.add(url)
                val target=if(mode.get()=="different-detail") other else course
                val name=if(target==other) "Unrelated detail" else "The published course"
                PublicCourseDetails.parse(target,Jsoup.parse("<main><header class='course-head'>"+
                    "<h1 class='course-head__title'>"+name+"</h1></header></main>",target))
            })
    } }
    fun exists(tag:String)=ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    fun await(tag:String)=ui.waitUntil(18000){exists(tag)}
    fun pressDetails() {
        ui.onNode(hasText("Details",substring=true) and hasClickAction()).assertIsDisplayed().performClick()
        ui.runOnIdle { assertTrue("Guide Details handed off to an external route instead of opening its matching public course",outside.isEmpty()) }
    }
    ui.onNodeWithTag("home-list").performScrollToNode(hasTestTag("course-1"))
    ui.onNodeWithTag("course-1").performClick()
    pressDetails()
    await("public-course-detail")
    ui.onNodeWithText("The published course").assertIsDisplayed()
    ui.onNodeWithText("Unrelated detail").assertDoesNotExist()
    assertEquals(listOf(Site.CATALOG,course),reads.toList())

    mode.set("withdrawn")
    ui.onNodeWithContentDescription("Refresh").performClick()
    await("guide-course-unavailable")
    ui.onNodeWithText("The published course").assertDoesNotExist()
    ui.onNodeWithTag("public-course-detail").assertDoesNotExist()
    assertEquals(listOf(Site.CATALOG,course,Site.CATALOG),reads.toList())

    mode.set("listed")
    ui.onNodeWithContentDescription("Refresh").performClick()
    await("public-course-detail")
    ui.onNodeWithText("The published course").assertIsDisplayed()
    mode.set("different-detail")
    restoration.emulateSavedInstanceStateRestore()
    await("guide-course-unavailable")
    ui.onNodeWithText("Unrelated detail").assertDoesNotExist()
    ui.onNodeWithText("The published course").assertDoesNotExist()
    ui.onNodeWithContentDescription("Back").performClick()
    ui.onNodeWithText("Learn the Quran in 600 minutes").assertIsDisplayed()
    ui.onNodeWithTag("lesson-0").assertExists()
    ui.onNodeWithTag("public-course-search").assertDoesNotExist()
    assertEquals(listOf(Site.CATALOG,course,Site.CATALOG,Site.CATALOG,course,Site.CATALOG,course),reads.toList())
    assertTrue(outside.isEmpty())
}
