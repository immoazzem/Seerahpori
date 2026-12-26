package dev.mh.seerahpori

import android.os.Bundle
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CampaignCurriculumDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()

    @Test fun browseThePublishedCampaignOutlineOpenANonFirstFreeClassAndReturn() {
        val campaign=Jsoup.connect(PublicCampaign.URL).followRedirects(false).timeout(18000).get()
        val block=campaign.select("main section.curriculum-card[aria-labelledby=lp-curriculum]").single()
        val mods=block.select("details.curriculum__module")
        val rows=mods.select("li.curriculum__lesson")
        val free=rows.filter { it.hasClass("is-free") }
        val hero=campaign.select(".lp-hero__actions > a.lp-hero__free[href]").single().absUrl("href")
        val course=requireNotNull(Student.preview(hero))
        val official=PublicCourseDetails.fetch(course.url)
        data class SampleRow(val number:String,val title:String,val url:String)
        fun moduleTitle(row:org.jsoup.nodes.Element):String = row.closest("details.curriculum__module")!!.select("summary .curriculum__title").single().text()
        val verified=free.mapNotNull { row ->
            val title=row.select(".curriculum__lesson-title").single().text()
            val number=row.select(".curriculum__lesson-no").single().text()
            val detail=official.select("main li.curriculum__lesson.is-free").singleOrNull {
                moduleTitle(it)==moduleTitle(row) && it.select(".curriculum__lesson-no").single().text()==number && it.select(".curriculum__lesson-title").single().text()==title
            } ?: return@mapNotNull null
            val watch=detail.select("a.curriculum__watch[href]").singleOrNull() ?: return@mapNotNull null
            if(watch.hasAttr("download") || watch.hasAttr("onclick")) return@mapNotNull null
            val url=watch.absUrl("href")
            SampleRow(number,title,url).takeIf { Student.preview(it.url)==course }
        }
        assertTrue(mods.size>1 && rows.size>free.size && verified.size>1)
        assertEquals("Oracle lesson destinations must be unambiguous",verified.size,verified.map { it.url }.distinct().size)
        val selected=verified.first { it.url!=hero }
        val locked=rows.first { !it.hasClass("is-free") }
        val lockedNo=locked.select(".curriculum__lesson-no").single().text()
        fun await(tag:String)=ui.waitUntil(35000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        val ins=InstrumentationRegistry.getInstrumentation()
        val prefs=ui.activity.getSharedPreferences("shelf",android.content.Context.MODE_PRIVATE)
        assertTrue("This run requires the disposable upgrade fixture",prefs.getBoolean("upgradeTest",false))
        val key="seconds:"+selected.url
        val oldSecs=if(prefs.contains(key)) prefs.getInt(key,0) else null
        val recent=prefs.getString("last-public",null)
        var classroom:ClassroomActivity?=null
        fun closeClass(){
            val closing=classroom ?: return
            ins.runOnMainSync { closing.onBackPressedDispatcher.onBackPressed() }
            ui.waitUntil(10000){var destroyed=false;ins.runOnMainSync {destroyed=closing.isDestroyed};destroyed}
            classroom=null
        }
        try {
            ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"));ui.onNodeWithText("All courses").performClick()
            await("public-course-search")
            val query="কমপ্লিট লার্নিং বান্ডেল"
            ui.onNodeWithTag("public-course-search").performTextInput(query)
            ui.onNodeWithTag("public-course-list").performScrollToNode(hasText("View details"));ui.onNodeWithText("View details").performClick()
            await("public-course-detail")
            ui.onNodeWithTag("public-course-detail").performScrollToNode(hasTestTag("view-campaign"));ui.onNodeWithTag("view-campaign").performClick()
            await("campaign-list")
            ui.onNodeWithTag("campaign-list").performScrollToNode(hasTestTag("campaign-curriculum-open"))
            ui.onNodeWithTag("campaign-curriculum-open").performClick();await("campaign-curriculum-rows")
            ui.onNodeWithTag("campaign-curriculum-count").assertTextEquals("${mods.size} modules · ${rows.size} listed classes · ${free.size} marked free")
            val search=ui.onNodeWithTag("campaign-curriculum-search")
            search.performTextReplacement(lockedNo.substringAfterLast(" "))
            ui.onNodeWithText(locked.select(".curriculum__lesson-title").single().text()).assertExists()
            ui.onAllNodesWithText("Open free lesson").assertCountEquals(0)
            // Visit every advertised free row. Confirm the action carries the exact separately
            // published ordinary-course URL (or that none was inferred); only one is actually opened.
            for(row in free) {
                val number=row.select(".curriculum__lesson-no").single().text()
                val title=row.select(".curriculum__lesson-title").single().text()
                val expected=verified.singleOrNull { it.number==number && it.title==title }
                search.performTextReplacement(number.substringAfterLast(" "))
                ui.onNodeWithText(title).assertExists()
                ui.onAllNodesWithText("Open free lesson").assertCountEquals(if(expected==null) 0 else 1)
                if(expected!=null) ui.onNodeWithTag("campaign-curriculum-play:"+expected.url).assertIsEnabled()
            }
            search.performTextReplacement(selected.number.substringAfterLast(" "))
            ui.onNodeWithText(selected.title).assertExists()
            ui.onNodeWithTag("campaign-curriculum-play:"+selected.url).performClick()
            ui.waitUntil(35000){ins.runOnMainSync { classroom=ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                .filterIsInstance<ClassroomActivity>().singleOrNull() };classroom!=null}
            assertEquals(selected.url,classroom!!.intent.getStringExtra(ClassroomActivity.URL));closeClass()
            await("campaign-curriculum-search")
            search.assertTextContains(selected.number.substringAfterLast(" "))
            ui.onNodeWithText(selected.title).assertExists()
            ui.onNodeWithTag("campaign-curriculum-back").performClick();await("campaign-list")
            ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() };await("public-course-detail")
            ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() };await("public-course-search")
            ui.onNodeWithTag("public-course-search").assertTextContains(query)
            ins.sendStatus(2,Bundle().apply{putString("stream","Published campaign curriculum: ${mods.size} modules, ${rows.size} classes, ${free.size} marked free, ${verified.size} individually verified native action targets. Opened non-first ${selected.number}, locked row inert, returned to same search and bundle.\n")})
        } finally {
            if(classroom!=null) closeClass()
            ins.waitForIdleSync()
            val restore=prefs.edit()
            if(oldSecs==null)restore.remove(key) else restore.putInt(key,oldSecs)
            if(recent==null)restore.remove("last-public") else restore.putString("last-public",recent)
            assertTrue(restore.commit())
        }
    }
}
