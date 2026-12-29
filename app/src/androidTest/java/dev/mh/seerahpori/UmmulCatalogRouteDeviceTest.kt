package dev.mh.seerahpori

import android.os.Bundle
import android.os.SystemClock
import android.view.WindowInsets
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** One real, unmodified launcher journey. No injected loader, fake response, browser, retries,
 * raw UI dumps, media view, account, enrollment or assignment. Capture failures BEFORE teardown. */
@RunWith(AndroidJUnit4::class)
class UmmulCatalogRouteDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val ins get()=InstrumentationRegistry.getInstrumentation()
    private val slug="ummul-muminin-11"
    private val url=Site.CATALOG+"/"+slug
    private val list="public-course-list"
    private val search="public-course-search"
    private val detail="public-course-detail"
    private val chip="public-homework-filter"
    private data class Row(val no:String,val title:String,val marked:Boolean)
    private data class Module(val title:String,val rows:List<Row>)
    private data class Source(val title:String,val groups:List<Module>,val summaryTag:String)
    private fun note(s:String)=ins.sendStatus(2,Bundle().apply{putString("stream","UMMUL-ROUTE "+s+"\n")})
    private fun tag(s:String)=ui.onNodeWithTag(s)
    private fun exists(s:SemanticsMatcher)=ui.onAllNodes(s).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()
    private fun hasTag(s:String)=exists(hasTestTag(s))
    private fun hasLabel(s:String)=exists(hasText(s))
    private fun await(s:String)=ui.waitUntil(45000){hasTag(s)}
    private fun front():String {
        var result="none"
        ins.runOnMainSync {
            val a=ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).singleOrNull()
            result=if(a==null) "none" else if(a is MainActivity) "main" else "other"
        }
        return result
    }
    private fun ime():Boolean {
        var v=false
        ins.runOnMainSync{
            val a=ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).singleOrNull()
            v=a?.window?.decorView?.rootWindowInsets?.isVisible(WindowInsets.Type.ime())==true
        }
        return v
    }
    private data class Screen(val front:String,val catalog:Boolean,val list:Boolean,val header:Boolean,
        val loading:Boolean,val error:Boolean,val signin:Boolean,val withdrawn:Boolean,val ready:Boolean,val keyboard:Boolean)
    private fun screen()=Screen(front(),hasTag("public-course-catalog"),hasTag(list),hasLabel("Course details"),
        exists(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)),
        hasLabel("Couldn’t load this page"),hasLabel("Sign in to continue"),
        hasLabel("This item is no longer listed"),hasTag(detail),ime())
    private fun witness():Source {
        val doc=PublicCourses.fetch(Site.CATALOG)
        check(doc.location()==Site.CATALOG)
        val links=doc.select("main section.courses article.course-card:not(.bundle-card) .course-card__title a[href]")
        val card=links.single { it.absUrl("href")==url }
        val title=card.text()
        check(title.isNotBlank() && links.count { it.text()==title }==1)
        val index=PublicCourseCategories.parse(Site.CATALOG,doc)
        val item=PublicCourses.search(index.items,title).single()
        check(item.url==url && !item.bundle && item.title==title)
        // This existing production summary semantics key is derived from the item's real URL, not the search text.
        check(item.summary.isNotEmpty())
        val summaryTag=if(PublicCardSummaries.compact(item.summary).isEmpty()) "card-summary-toggle-"+slug else "card-summary-"+slug
        val d=PublicCourseDetails.fetch(url)
        check(d.location()==url && d.select("head link[rel=canonical][href]").single().absUrl("href")==url)
        check(d.select("main h1.course-head__title").single().text()==title)
        val groups=d.select("main details.curriculum__module").map { m ->
            val rows=m.select("ol.curriculum__lessons > li.curriculum__lesson").map { row ->
                val number=row.select(".curriculum__lesson-no").single().text()
                val label=row.select(".curriculum__lesson-title").single().text()
                // Strong dated negative control: even an unknown or hidden public tag invalidates this observation.
                Row(number,label,row.select(".curriculum__tag").isNotEmpty())
            }
            Module(m.select(".curriculum__title").single().text(),rows)
        }
        val all=groups.flatMap { it.rows }
        check(groups.size==13 && groups.all{it.rows.isNotEmpty()} && all.size==26 && all.map{it.no}.distinct().size==26)
        check(all.none{it.marked})
        val parsed=PublicCourseDetails.parse(url,d)
        check(parsed.url==url && parsed.title==title && !parsed.bundle)
        check(parsed.modules.map{Module(it.title,it.lessons.map{x->Row(x.number,x.title,x.advertisesHomework)})}==groups)
        note("witness catalog=200 ordinaryTarget=$url oneFullTitleMatch=true; detail=200 canonicalMatches=true H1Matches=true; independentMarkup=0/26 in 13 modules; productionParserMatchesEveryRow=true")
        return Source(title,groups,summaryTag)
    }
    @Test fun freshHomeOpensOnlyTheAdvertisedOrdinaryUmmulCourseAndBackRestoresItsIdentity() {
        var phase="witness";var title="";var tapped=false;var completed=0
        val states=linkedSetOf<String>()
        fun back()=ui.activityRule.scenario.onActivity{it.onBackPressedDispatcher.onBackPressed()}
        fun expectHeader()=hasText(title) and hasAnyAncestor(hasTestTag(detail))
        try {
            val src=witness();title=src.title;phase="home"
            check(front()=="main");tag("home-list").performScrollToNode(hasText("All courses"))
            ui.onNodeWithText("All courses").assertIsDisplayed().performClick();await(search)
            phase="search";tag(search).performTextReplacement(title)
            ui.waitUntil(45000) { hasLabel("1 results") }
            tag(search).assertTextContains(title)
            val heading=hasText(title) and !hasSetTextAction() and hasAnyAncestor(hasTestTag(list))
            tag(list).performScrollToNode(heading);ui.onNode(heading).assertExists()
            tag(list).performScrollToNode(hasTestTag(src.summaryTag));tag(src.summaryTag).assertExists()
            phase="button";tag(list).performScrollToNode(hasText("View details"))
            val button=ui.onNode(hasText("View details") and hasAnyAncestor(hasTestTag(list)))
            button.performScrollTo().assertIsDisplayed().assertHasClickAction()
            note("preTap actualNativeCardId="+slug+" oneFilteredResult=true exactTitle=true oneVisibleDetails=true "+screen())
            phase="after_tap";val start=SystemClock.elapsedRealtime()
            button.performClick();tapped=true
            ui.waitUntil(45000) {
                val s=screen();states.add(s.toString())
                s.ready || s.error || s.signin || s.withdrawn
            }
            val s=screen()
            note("afterTap elapsedMs="+(SystemClock.elapsedRealtime()-start)+" states="+states.joinToString(" | "))
            check(s.front=="main" && s.header && s.ready && !s.list && !s.error && !s.signin && !s.withdrawn)
            phase="target_identity";tag(detail).performScrollToNode(expectHeader());ui.onNode(expectHeader()).assertIsDisplayed()
            note("nativeDetail verified=exact publisher H1 inside the ordinary detail for "+url)
            phase="outline";tag(detail).performScrollToNode(hasText("Public course outline"))
            ui.onNodeWithText("Public course outline").assertIsDisplayed();tag(chip).assertDoesNotExist()
            for((i,module) in src.groups.withIndex()) {
                phase="module_"+(i+1)
                val toggle="course-module-toggle:"+i
                tag(detail).performScrollToNode(hasTestTag(toggle))
                ui.onNode(hasText(module.title) and hasAnyAncestor(hasTestTag(detail))).assertExists()
                tag(toggle).performScrollTo().performClick()
                for(row in module.rows) {
                    val key="course-lesson:"+row.no
                    tag(detail).performScrollToNode(hasTestTag(key))
                    tag(key).performScrollTo().assertIsDisplayed().assertTextEquals(row.no+" · "+row.title)
                    tag("public-homework-label:"+row.no).assertDoesNotExist()
                    completed++
                }
                tag(detail).performScrollToNode(hasTestTag(toggle));tag(toggle).performScrollTo().performClick()
            }
            check(completed==26 && front()=="main");note("visibleRowsMatched=26/26 across 13 native modules; individualHomeworkLabels=0; filterAbsentAtOutline=true")
            phase="back";back();await(search);tag(search).assertTextContains(title)
            ui.onNodeWithText("1 results").assertExists()
            tag(list).performScrollToNode(hasTestTag(src.summaryTag));tag(src.summaryTag).assertExists()
            check(front()=="main" && !hasTag(detail));note("Back restored the exact full query and same slug-keyed native catalog card; no retry, handoff, media or account action.")
        } catch(t:Throwable) {
            // Compose assertion messages can contain an entire UI tree. Keep only our fixed, non-sensitive state.
            val s=runCatching{screen()}.getOrNull()
            note("failure phase="+phase+" exceptionType="+t.javaClass.simpleName+" observedRows="+completed+" beforeTeardown="+s+" transitions="+states.joinToString(" | "))
            if(tapped && s?.front=="main" && s.header && !s.list && phase!="back") {
                val restored=runCatching { back();await(search);tag(search).assertTextContains(title);true }.getOrDefault(false)
                note("failureReturn via native Back restoredSelectedQuery="+restored)
            }
            throw AssertionError("UMMUL-ROUTE held at "+phase+" ("+t.javaClass.simpleName+"); see allowlisted checkpoint above.")
        }
    }
}
