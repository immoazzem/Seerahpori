package dev.mh.seerahpori

import android.os.Bundle
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Fresh public HTML is the oracle; neither this test nor the filter opens an assignment or a paid class. */
@RunWith(AndroidJUnit4::class)
class PublicHomeworkDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val ins get()=InstrumentationRegistry.getInstrumentation()
    private data class Row(val number:String,val title:String,val marked:Boolean,val watch:Boolean)
    private data class Source(val title:String,val modules:List<List<Row>>) {
        val total get()=modules.sumOf { it.size }
        val count get()=modules.sumOf { m -> m.count { it.marked } }
    }
    private fun source(course:Course):Source {
        val doc=PublicCourseDetails.fetch(course.url)
        assertEquals(course.url,doc.location())
        val modules=doc.select("main details.curriculum__module").map { m ->
            m.select("ol.curriculum__lessons > li.curriculum__lesson").map { row ->
                val body=row.select("span.curriculum__lesson-body").single()
                val tags=body.children().filter { it.hasClass("curriculum__tag") }
                require(tags.size<=1 && tags.all { it.ownText()=="হোমওয়ার্ক" && !it.hasAttr("hidden") })
                Row(body.select(".curriculum__lesson-no").single().text(),
                    body.select(".curriculum__lesson-title").single().text(),tags.isNotEmpty(),
                    row.hasClass("is-free") && row.select("a.curriculum__watch[href]").isNotEmpty())
            }
        }
        return Source(doc.select("main h1.course-head__title").single().text(),modules)
    }
    private fun note(text:String)=ins.sendStatus(2,Bundle().apply {putString("stream","PUBLIC-HOMEWORK "+text+"\n")})
    private fun await(tag:String,ms:Long=45000) {
        ui.waitUntil(ms) { ui.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() }
    }
    private fun front()=run {
        var name:String?=null
        ins.runOnMainSync { name=ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).singleOrNull()?.javaClass?.name }
        name
    }
    private fun go(list:String,tag:String) {
        ui.onNodeWithTag(list).performScrollToNode(hasTestTag(tag))
        ui.onNodeWithTag(tag).performClick()
    }
    private val chip="public-homework-filter"
    private val detail="public-course-detail"
    @Test fun guestCatalogShowsOnlyIndividuallyMarkedRowsOnTheSelectedCourse() {
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"))
        ui.onNodeWithText("All courses").performClick();await("public-course-search")
        for((n,course) in courses.withIndex()) {
            val src=source(course)
            val search=ui.onNodeWithTag("public-course-search")
            search.performTextClearance();search.performTextInput(src.title)
            ui.onNodeWithTag("public-course-list").performScrollToNode(hasText("View details"))
            ui.onNodeWithText("View details").performClick();await(detail)
            if(n==0) {
                assertTrue("Both marked and unmarked reference classes must exist",src.count in 1 until src.total)
                val i=src.modules.indexOfFirst { m -> m.any { it.marked && !it.watch } && m.any { !it.marked && !it.watch } }
                assertTrue(i>=0)
                val m=src.modules[i];val pos=m.first { it.marked && !it.watch };val neg=m.first { !it.marked && !it.watch }
                val toggle="course-module-toggle:"+i
                val title="course-lesson:"+neg.number
                val label="public-homework-label:"+pos.number
                go(detail,toggle)
                ui.onNodeWithTag(detail).performScrollToNode(hasTestTag(title))
                ui.onNodeWithTag(title).assertTextContains(neg.title,substring=true)
                ui.onNodeWithTag("public-homework-label:"+neg.number).assertDoesNotExist()
                ui.onNodeWithTag(detail).performScrollToNode(hasTestTag(label))
                ui.onNodeWithTag(label).assertTextEquals("Homework").assertHasNoClickAction()
                go(detail,toggle)
                ui.onNodeWithTag(detail).performScrollToNode(hasTestTag(chip))
                ui.onNodeWithTag(chip).assertTextContains("Homework-marked classes ("+src.count+")").performClick()
                go(detail,toggle)
                ui.onNodeWithTag(detail).performScrollToNode(hasTestTag(label))
                ui.onNodeWithTag(label).assertTextEquals("Homework")
                ui.onNodeWithTag(title).assertDoesNotExist()
                assertEquals(MainActivity::class.java.name,front())
                note(course.slug+" marked="+src.count+"/"+src.total+"; mixed module "+(i+1)+" kept its marked locked class and filtered out its unmarked neighbor.")
            } else {
                assertEquals("Independent negative-control course changed",0,src.count)
                ui.onNodeWithTag(detail).performScrollToNode(hasText("Public course outline"))
                ui.onNodeWithTag(chip).assertDoesNotExist()
                go(detail,"course-module-toggle:0")
                val first=src.modules.first().first()
                ui.onNodeWithTag(detail).performScrollToNode(hasTestTag("course-lesson:"+first.number))
                ui.onNodeWithTag("public-homework-label:"+first.number).assertDoesNotExist()
                note(course.slug+" marked=0/"+src.total+"; normal curriculum remains, with no homework filter.")
            }
            ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            await("public-course-search");search.assertTextContains(src.title)
        }
    }

    @Test fun freeClassOutlineCombinesPublishedHomeworkAndNumberSearchWithoutStartingPlayback() {
        val src=source(courses.first())
        val all=src.modules.flatten();val pos=all.first { it.marked && !it.watch };val neg=all.first { !it.marked && !it.watch }
        fun find(r:Row) {
            ui.onNodeWithTag("preview-outline-search").performTextReplacement(r.number.substringAfterLast(' '))
            ui.onNodeWithTag("preview-outline-search").performImeAction()
        }
        ui.onNodeWithTag("home-list").performScrollToNode(hasTestTag("course-0"));ui.onNodeWithTag("course-0").performClick()
        ui.onNodeWithTag("lesson-1").performScrollTo().performClick()
        await("start-android-video");await("preview-course-outline");ui.onNodeWithTag("preview-course-outline").performClick()
        await(chip);assertEquals(PublicPreviewOutlineActivity::class.java.name,front())
        ui.onNodeWithTag(chip).assertTextContains("Homework-marked classes ("+src.count+")")
        find(neg);ui.onNodeWithText(neg.title).assertExists()
        ui.onNodeWithTag(chip).performClick();ui.onNodeWithText("No matching classes").assertExists()
        ui.onNodeWithText(neg.title).assertDoesNotExist()
        find(pos);ui.onNodeWithText(pos.title).assertExists()
        ui.onNodeWithTag("public-homework-label:"+pos.number).assertTextEquals("Homework").assertHasNoClickAction()
        ui.onNodeWithText("Outline only").assertExists();ui.onNodeWithText("Open free lesson").assertDoesNotExist()
        ui.onNodeWithContentDescription("Back to lesson").performClick()
        await("start-android-video")
        assertEquals(ClassroomActivity::class.java.name,front())
        note("Guest outline: "+pos.number+" remained a non-playable marked reference; "+neg.number+" matched ordinary search but not the homework filter. Back returned to the idle classroom; Play was not tapped.")
    }
}
