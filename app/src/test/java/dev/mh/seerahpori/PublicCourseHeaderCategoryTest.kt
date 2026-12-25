package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PublicCourseHeaderCategoryTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val all=Site.CATALOG
    private val url=all+"/origin"
    private val target=all+"?category=category-a1b2c3"
    private val peer=all+"/peer"
    private val tag="course-header-category"
    private val link="<a class='course-head__category' href='/courses?category=category-a1b2c3'>History</a>"
    private val header=AtomicReference(link)
    private val member=AtomicBoolean(true)
    private val reads=CopyOnWriteArrayList<String>()
    private val opens=CopyOnWriteArrayList<String>()
    private fun card(u:String,t:String)=PublicCourse(u,t,"","","","",false,"")
    private fun listed(u:String):PublicCourseIndex {
        require(u==all || u==target); reads+=u
        val rows=when {
            u==all || member.get() -> listOf(card(url,"Origin course"),card(peer,"Peer course"))
            else -> listOf(card(peer,"Peer course"))
        }
        return PublicCourseIndex(rows,listOf(PublicCourseFilter(all,"All",2),PublicCourseFilter(target,"History",rows.size)))
    }
    private fun read(u:String)=PublicCourseDetails.parse(u,Jsoup.parse("""<main><div class='course-layout'>
        <div class='course-main'><header class='course-head'>${header.get()}<h1 class='course-head__title'>Course detail</h1>
        <p class='course-head__desc'>First paragraph</p><p class='course-head__desc'>Extra paragraph</p></header></div></div></main>"""))
    private fun await(t:String)=ui.waitUntil(15000){ui.onAllNodesWithTag(t).fetchSemanticsNodes().isNotEmpty()}
    private fun text(s:String)=ui.waitUntil(15000){ui.onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty()}
    private fun back()=ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
    private fun enter(){
        ui.setContent { StudyTheme(true) {PublicCourseCatalog({error("Exited catalog")},{opens+=it},::listed,::read)} }
        await("public-course-search");ui.onNodeWithTag("public-course-search").performTextInput("Origin")
        ui.onNodeWithText("View details").performClick();await("public-course-detail")
    }
    @Test fun publishedHeaderCategoryOpensIndependentNativeCatalogAndBackRestoresCourseAndSearch(){
        enter();ui.onNodeWithText("Read full overview").performClick()
        ui.onNodeWithTag(tag).assertExists().performClick()
        await("public-course-search");ui.onNodeWithTag("course-filter-category-a1b2c3").assertIsSelected()
        ui.onNodeWithTag("public-course-search").performTextInput("Peer")
        ui.onNodeWithText("Peer course").assertExists();ui.onNodeWithText("Origin course").assertDoesNotExist()
        back();await("public-course-detail");ui.onNodeWithText("Show less").assertExists()
        back();await("public-course-search");ui.onNodeWithTag("public-course-search").assertTextContains("Origin")
        ui.runOnIdle {assertTrue(target in reads);assertTrue(opens.isEmpty())}
    }
    @Test fun staleMembershipCannotPresentSomeOtherCategoryAsTheCourseDestination(){
        enter();member.set(false);ui.onNodeWithTag(tag).assertExists().performClick()
        await("course-category-unavailable");ui.onNodeWithTag("public-course-list").assertDoesNotExist()
        back();await("public-course-detail");ui.runOnIdle{assertTrue(opens.isEmpty())}
    }
    @Test fun fakeForeignUnknownDuplicatedHiddenOrWithdrawnAffordanceNeverNavigates(){
        enter()
        val invalid=listOf(link.replace("category-a1b2c3","category-000000"),link.replace("History","Different label"),
            link.replace("href='/courses","href='https://outside.invalid/courses"),link.replace("?category=category-a1b2c3",""),
            link+link,link.replace("<a ","<a hidden "),"<div>$link</div>","")
        for(value in invalid){
            header.set(value);ui.onNodeWithContentDescription("Refresh").performClick();await("public-course-detail")
            ui.onNodeWithTag(tag).assertDoesNotExist()
        }
        ui.runOnIdle {assertFalse(target in reads);assertTrue(opens.isEmpty())}
    }
}
