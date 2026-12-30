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
import org.jsoup.nodes.Document
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Real guest MainActivity, ordinary public pages only. No injected loaders, raw UI dumps,
 * retries, links out, media, account or assignment actions. */
@RunWith(AndroidJUnit4::class)
class UmmulCatalogRouteDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val ins get()=InstrumentationRegistry.getInstrumentation()
    private val list="public-course-list"
    private val search="public-course-search"
    private val detail="public-course-detail"
    private val chip="public-homework-filter"
    // Dated witness: a publisher change holds this observation rather than blessing a new count.
    private data class Target(val slug:String,val modules:Int,val total:Int,val marked:Int) {
        val url get()=Site.CATALOG+"/"+slug
    }
    private val sequence=listOf(Target("seerah-shikkha",9,62,58),Target("quran-shikhi",16,55,0),
        Target("ummul-muminin-11",13,26,0))
    private data class Row(val no:String,val title:String,val marked:Boolean,val free:Boolean)
    private data class Module(val title:String,val rows:List<Row>)
    private data class Source(val target:Target,val title:String,val groups:List<Module>,val card:String)
    private fun note(line:String)=ins.sendStatus(2,Bundle().apply{putString("stream","CATALOG-SEQUENCE "+line+"\n")})
    private fun tag(s:String)=ui.onNodeWithTag(s)
    private fun exists(m:SemanticsMatcher)=ui.onAllNodes(m).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()
    private fun hasTag(s:String)=exists(hasTestTag(s))
    private fun hasLabel(s:String)=exists(hasText(s))
    private fun await(s:String)=ui.waitUntil(45000){hasTag(s)}
    private fun titleIn(s:Source,container:String)=hasText(s.title) and !hasSetTextAction() and hasAnyAncestor(hasTestTag(container))
    private fun back()=ui.activityRule.scenario.onActivity{it.onBackPressedDispatcher.onBackPressed()}
    private fun fieldValue()=tag(search).fetchSemanticsNode().config[SemanticsProperties.EditableText].text
    private fun fieldIdentity(sources:List<Source>):String {
        if(!hasTag(search)) return "not-composed"
        val value=fieldValue()
        return if(value.isEmpty()) "empty" else sources.singleOrNull{it.title==value}?.target?.slug ?: "other"
    }
    private data class Screen(val front:String,val catalog:Boolean,val list:Boolean,val header:Boolean,
        val loading:Boolean,val error:Boolean,val signin:Boolean,val withdrawn:Boolean,val ready:Boolean,val ime:Boolean)
    private fun screen():Screen {
        var active="none";var ime=false
        ins.runOnMainSync {
            val a=ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).singleOrNull()
            active=if(a==null) "none" else if(a is MainActivity) "main" else "other"
            ime=a?.window?.decorView?.rootWindowInsets?.isVisible(WindowInsets.Type.ime())==true
        }
        return Screen(active,hasTag("public-course-catalog"),hasTag(list),hasLabel("Course details"),
            exists(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)),
            hasLabel("Couldn’t load this page"),hasLabel("Sign in to continue"),
            hasLabel("This item is no longer listed"),hasTag(detail),ime)
    }
    private fun witness(t:Target,catalog:Document,index:PublicCourseIndex):Source {
        val links=catalog.select("main section.courses article.course-card:not(.bundle-card) .course-card__title a[href]")
        val title=links.single { it.absUrl("href")==t.url }.text()
        check(title.isNotBlank() && title.length<=100 && links.count { it.text()==title }==1)
        // Include bundles and categories in the exact same search candidates as the real screen.
        val hit=PublicCourses.search(index.items,title).single()
        check(!hit.bundle && hit.url==t.url && hit.title==title && hit.summary.isNotEmpty())
        val card=if(PublicCardSummaries.compact(hit.summary).isEmpty()) "card-summary-toggle-"+t.slug else "card-summary-"+t.slug
        val doc=PublicCourseDetails.fetch(t.url)
        check(doc.location()==t.url && doc.select("head link[rel=canonical][href]").single().absUrl("href")==t.url)
        check(doc.select("main h1.course-head__title").single().text()==title)
        val groups=doc.select("main details.curriculum__module").map { m ->
            val rows=m.select("ol.curriculum__lessons > li.curriculum__lesson").map { row ->
                val body=row.children().single { it.normalName()=="span" && it.hasClass("curriculum__lesson-body") }
                val tags=row.select(".curriculum__tag")
                check(tags.size<=1 && tags.all { badge ->
                    badge.parent()===body && badge.normalName()=="span" && badge.ownText()=="হোমওয়ার্ক" &&
                        (listOf(badge)+badge.parents()).none { it.hasAttr("hidden") || it.hasAttr("inert") ||
                            it.attr("aria-hidden").equals("true",true) }
                })
                Row(body.select(".curriculum__lesson-no").single().text(),body.select(".curriculum__lesson-title").single().text(),
                    tags.isNotEmpty(),row.hasClass("is-free"))
            }
            Module(m.select(".curriculum__title").single().text(),rows)
        }
        val rows=groups.flatMap { it.rows }
        check(groups.size==t.modules && groups.all{it.rows.isNotEmpty()} && rows.size==t.total &&
            rows.all{it.no.isNotBlank() && it.title.isNotBlank()} && rows.map{it.no}.distinct().size==rows.size &&
            rows.count{it.marked}==t.marked)
        val parsed=PublicCourseDetails.parse(t.url,doc)
        check(parsed.url==t.url && parsed.title==title && !parsed.bundle &&
            parsed.modules.map{Module(it.title,it.lessons.map{x->Row(x.number,x.title,x.advertisesHomework,x.free)})}==groups)
        note("witness="+t.slug+" fullTitleHits=1 ordinary=true canonicalAndH1=true modules="+groups.size+
            " publicMarks="+t.marked+"/"+rows.size+" parserMatchesEveryNumberTitleAndMarker=true")
        return Source(t,title,groups,card)
    }
    private fun verifyCard(src:Source) {
        // The query field can be off-screen after Back. Test the value after returning to the actual field.
        tag(list).performScrollToIndex(0)
        check(fieldValue()==src.title)
        ui.onNodeWithText("1 results").assertExists()
        val heading=titleIn(src,list)
        tag(list).performScrollToNode(heading);ui.onNode(heading).performScrollTo().assertIsDisplayed()
        tag(list).performScrollToNode(hasTestTag(src.card));tag(src.card).performScrollTo().assertIsDisplayed()
    }
    private fun openOrClose(i:Int) {
        val toggle="course-module-toggle:"+i
        tag(detail).performScrollToNode(hasTestTag(toggle));tag(toggle).performScrollTo().performClick()
    }
    private fun itemKey(r:Row)="course-lesson:"+r.no
    private fun scrollTo(s:String) {
        tag(detail).performScrollToNode(hasTestTag(s));tag(s).performScrollTo().assertIsDisplayed()
    }
    private fun exhaustiveMissing(s:String) {
        // The lazy list can drop valid offscreen children. Absence only counts after a full traversal
        // with the relevant module expanded (or when proving the whole module was removed).
        val failure=try { tag(detail).performScrollToNode(hasTestTag(s));null } catch(e:AssertionError){e}
        check(failure!=null && failure.message.orEmpty().contains("No node found that matches") &&
            failure.message.orEmpty().contains("in scrollable container"))
    }
    private fun verifyOutline(src:Source,filtered:Boolean,progress:(String)->Unit):Pair<Int,Int> {
        var rows=0;var marks=0
        for((i,m) in src.groups.withIndex()) {
            val phase=(if(filtered) "filtered" else "all")+"_module_"+(i+1)
            progress(phase)
            val shown=if(filtered) m.rows.filter{it.marked} else m.rows
            val toggle="course-module-toggle:"+i
            if(shown.isEmpty()) { exhaustiveMissing(toggle);continue }
            tag(detail).performScrollToNode(hasTestTag(toggle))
            ui.onNode(hasText(m.title) and hasAnyAncestor(hasTestTag(detail))).assertExists()
            openOrClose(i)
            for((j,r) in shown.withIndex()) {
                progress(phase+"_row_"+(j+1))
                val key=itemKey(r)
                scrollTo(key);tag(key).assertTextEquals(r.no+" · "+r.title)
                val badge="public-homework-label:"+r.no
                if(r.marked) {
                    scrollTo(badge);tag(badge).assertTextEquals("Homework").assertHasNoClickAction();marks++
                } else tag(badge).assertDoesNotExist()
                rows++
            }
            progress(phase+"_exclusions")
            if(filtered) for(r in m.rows.filterNot{it.marked}) exhaustiveMissing(itemKey(r))
            openOrClose(i)
        }
        val expected=if(filtered) src.target.marked else src.target.total
        check(rows==expected && marks==src.target.marked)
        return rows to marks
    }
    private fun journey(targets:List<Target>) {
        var phase="witness_catalog";var current:Source?=null;var tapped=false
        val known=mutableListOf<Source>();val returned=mutableListOf<String>();val states=linkedSetOf<Screen>()
        try {
            val doc=PublicCourses.fetch(Site.CATALOG);check(doc.location()==Site.CATALOG)
            val index=PublicCourseCategories.parse(Site.CATALOG,doc)
            for(t in targets) { phase="witness_"+t.slug;known+=witness(t,doc,index) }
            phase="home";val activity=ui.activity;check(screen().front=="main")
            tag("home-list").performScrollToNode(hasText("All courses"))
            ui.onNodeWithText("All courses").assertIsDisplayed().performClick();await(list)
            var previous="empty"
            for(src in known) {
                current=src;tapped=false;states.clear()
                val id=src.target.slug
                phase="replace_query";tag(list).performScrollToIndex(0)
                check(fieldIdentity(known)==previous)
                // Preserve the original sequence's two user editing actions instead of directly setting product state.
                tag(search).performTextClearance();tag(search).performTextInput(src.title)
                ui.waitUntil(45000){hasTag(search) && fieldValue()==src.title && hasLabel("1 results")}
                phase="select_exact_card";verifyCard(src)
                val action=hasText("View details") and hasClickAction() and hasAnyAncestor(hasTestTag(list))
                tag(list).performScrollToNode(action)
                val button=ui.onNode(action);button.performScrollTo().assertIsDisplayed().assertIsEnabled()
                val before=screen()
                check(before.front=="main" && before.list && !before.ready)
                note("beforeTap from="+previous+" exactQuery="+id+" matches=1 slugKeyedCard="+id+
                    " exactlyOneDetailsAction=true state="+before)
                phase="after_tap";val start=SystemClock.elapsedRealtime()
                button.performClick();tapped=true
                ui.waitUntil(45000) {
                    val seen=screen();states.add(seen)
                    seen.ready || seen.error || seen.signin || seen.withdrawn
                }
                val s=screen()
                note("afterTap target="+id+" elapsedMs="+(SystemClock.elapsedRealtime()-start)+" observations="+states.joinToString(" | "))
                check(s.front=="main" && s.header && s.ready && !s.list && !s.error && !s.signin && !s.withdrawn && ui.activity===activity)
                phase="detail_identity";val h=titleIn(src,detail)
                tag(detail).performScrollToNode(h);ui.onNode(h).assertIsDisplayed()
                note("detail="+id+" exactCanonicalH1InsideNativeDetail=true sameLauncher=true")
                phase="outline";tag(detail).performScrollToNode(hasText("Public course outline"))
                ui.onNodeWithText("Public course outline").assertIsDisplayed()
                if(src.target.marked==0) tag(chip).assertDoesNotExist() else {
                    scrollTo(chip);tag(chip).assertIsNotSelected().assertTextContains("Homework-marked classes ("+src.target.marked+")")
                }
                val (all,allMarked)=verifyOutline(src,false){phase=it}
                note("unfiltered="+id+" checkedVisibleRows="+all+" marks="+allMarked+" modules="+src.groups.size)
                var landingModule=0;var landingRow=src.groups.first().rows.first()
                if(src.target.marked>0) {
                    phase="activate_filter";scrollTo(chip);tag(chip).performClick().assertIsSelected()
                    val (filtered,filteredMarks)=verifyOutline(src,true){phase=it}
                    note("filtered="+id+" checkedVisibleRows="+filtered+" marks="+filteredMarks+
                        " excludedUnmarked="+(all-filtered)+" originalNumbersAndTitles=true")
                    // Leave the same mixed marked/unmarked module open as the earlier sequence.
                    landingModule=src.groups.indexOfFirst { m->m.rows.any{it.marked && !it.free} && m.rows.any{!it.marked && !it.free} }
                    check(landingModule>=0);landingRow=src.groups[landingModule].rows.first{it.marked && !it.free}
                }
                phase="before_back";openOrClose(landingModule);scrollTo(itemKey(landingRow))
                check(screen().front=="main")
                phase="back";back();await(list)
                note("backInitial="+id+" observedQuery="+fieldIdentity(known)+" state="+screen())
                phase="back_identity";verifyCard(src)
                check(ui.activity===activity && screen().front=="main" && !hasTag(detail))
                returned+=id;previous=id
                note("backVerified="+id+" exactQueryRestored=true exactCardRestored=true sameLauncher=true")
            }
            check(returned==targets.map{it.slug})
            note("complete="+returned.joinToString(">")+" catalogVisits=1 detailsTaps="+returned.size+" backReturns="+returned.size)
        } catch(t:Throwable) {
            // Do not publish exception text, semantics trees, URLs, visible field values or external content.
            val s=runCatching{screen()}.getOrNull()
            val q=runCatching{fieldIdentity(known)}.getOrDefault("unknown")
            val cards=runCatching{known.filter{hasTag(it.card)}.map{it.target.slug}}.getOrDefault(emptyList())
            val headings=runCatching{known.filter{exists(titleIn(it,detail))}.map{it.target.slug}}.getOrDefault(emptyList())
            note("failure phase="+phase+" target="+(current?.target?.slug ?: "none")+" exceptionType="+t.javaClass.simpleName+
                " beforeTeardown="+s+" field="+q+" composedKnownCards="+cards+" composedKnownDetailTitles="+headings+
                " observations="+states.joinToString(" | ")+" previouslyReturned="+returned)
            val src=current
            if(tapped && src!=null && s?.front=="main" && s.header && !s.list && !phase.startsWith("back")) {
                val restored=runCatching {back();await(list);verifyCard(src);true}.getOrDefault(false)
                note("diagnosticBack target="+src.target.slug+" exactQueryAndCardRestored="+restored+" originalGateStillFailed=true")
            }
            throw AssertionError("CATALOG-SEQUENCE held at "+phase+" ("+t.javaClass.simpleName+"); see allowlisted observations.")
        }
    }
    @Test fun freshHomeOpensOnlyTheAdvertisedOrdinaryUmmulCourseAndBackRestoresItsIdentity()=journey(listOf(sequence.last()))
    @Test fun threeOrdinaryCoursesAndHomeworkFiltersInOneGuestCatalogVisit()=journey(sequence)
}
