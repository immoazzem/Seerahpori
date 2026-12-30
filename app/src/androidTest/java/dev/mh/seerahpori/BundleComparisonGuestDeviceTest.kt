package dev.mh.seerahpori

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import kotlin.math.abs
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Anonymous real Home journey, plus an independent same-day public HTML witness. No injected
 * reader or external handoff: neither the generic price card nor introductory prose can pass it. */
@RunWith(AndroidJUnit4::class)
class BundleComparisonGuestDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private val ins get()=InstrumentationRegistry.getInstrumentation()
    private fun report(line:String)=ins.sendStatus(2,Bundle().apply{putString("stream","BUNDLE-COMPARISON "+line+"\n")})
    private fun tag(s:String)=ui.onNodeWithTag(s)
    private fun await(s:String)=ui.waitUntil(45000){ui.onAllNodesWithTag(s).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()}
    private fun front():Boolean {
        var same=false
        ins.runOnMainSync { same=ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).singleOrNull() is MainActivity }
        return same
    }
    private fun ime():Boolean {
        var yes=false
        ui.activityRule.scenario.onActivity { yes=it.window.decorView.rootWindowInsets?.isVisible(WindowInsets.Type.ime())==true }
        return yes
    }

    @Test fun guestReadsListedBundleComparisonAndBackRestoresTheSearchedCard() {
        val url=PublicCampaign.BUNDLE
        val list="public-course-list";val field="public-course-search";val detail="public-course-detail";val panel="bundle-price-comparison"
        var phase="independent_witness"
        try {
            val catalog=PublicCourses.fetch(Site.CATALOG)
            check(catalog.location()==Site.CATALOG)
            val card=catalog.select("main section.courses article.course-card.bundle-card").single { c ->
                c.select("a.course-card__link[href]").single().absUrl("href")==url
            }
            val title=card.select(".course-card__title").single().text()
            val ordinaryUrl=Site.CATALOG+"/quran-shikhi"
            val ordinaryCard=catalog.select("main section.courses article.course-card:not(.bundle-card)").single { c ->
                c.select(".course-card__title a[href]").single().absUrl("href")==ordinaryUrl
            }
            val ordinaryTitle=ordinaryCard.select(".course-card__title").single().text()
            val ordinaryFee=ordinaryCard.select(".course-card__final").single().text()
            // Independently scope the ordinary price to its exact non-bundle card on this same fresh listing.
            check(ordinaryUrl!=url && ordinaryTitle!=title && ordinaryFee=="৳৮৭০")
            val index=PublicCourseCategories.parse(Site.CATALOG,catalog).items
            val ordinary=index.single { it.url==ordinaryUrl }
            check(!ordinary.bundle && ordinary.title==ordinaryTitle && ordinary.price==ordinaryFee)
            val hit=PublicCourses.search(index,title).single()
            check(hit.bundle && hit.url==url && hit.title==title)
            val pub=PublicCourseDetails.fetch(url)
            check(pub.location()==url && pub.select("head link[rel=canonical]").single().absUrl("href")==url)
            check(pub.select("main h1").single().text()==title)
            val summary=pub.select("main .course-main > section[aria-labelledby=includes-heading] > .bundle-sum").single()
            check(summary.select(".bundle-sum__title").single().text()=="হিসাবটা দেখুন")
            val rows=summary.select("dl > div")
            check(rows.map { it.select("dt").single().text() }==listOf("আলাদা আলাদা কিনলে","বান্ডেলে নিলে"))
            val separate=rows[0].select("dd > del").single().text();val current=rows[1].select("dd").single().text()
            val saved=summary.select("p.bundle-sum__saved").single()
            val amount=saved.ownText().removePrefix("আপনার সাশ্রয় ");val pct=saved.select("span").single().text().removeSuffix("% কম")
            check(listOf(separate,current,amount,pct)==listOf("৳৪,৫০০","৳৫০০","৳৪,০০০","৮৯")) // dated witness, never production constants
            check(card.select(".course-card__final").single().text()==current)
            check(card.select(".course-card__original").single().text()==separate)
            check(hit.price==current && hit.original==separate && ordinaryFee!=current)
            report("source=unique_bundle canonical_h1_and_listing_match=true ordinary_exact_card=870 distinct_from_bundle=true separate=4500 bundle=500 saved=4000 percent=89")

            phase="home_catalog";check(front());tag("home-list").performScrollToNode(hasText("All courses"))
            ui.onNodeWithText("All courses").performClick();await(field)
            phase="query";tag(field).performTextInput(title)
            ui.waitUntil(45000){ui.onAllNodesWithText("1 results").fetchSemanticsNodes().size==1}
            if(ime()) {
                ui.activityRule.scenario.onActivity { activity ->
                    activity.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(activity.window.decorView.windowToken,0)
                }
                ui.waitUntil(5000){!ime()}
            }
            val selected=hasText(title) and !hasSetTextAction() and hasAnyAncestor(hasTestTag(list))
            tag(list).performScrollToNode(selected);ui.onNode(selected).assertExists()
            val action=hasText("View details") and hasClickAction() and hasAnyAncestor(hasTestTag(list))
            tag(list).performScrollToNode(action);ui.onNode(action).performScrollTo().assertIsDisplayed()
            fun position()=ui.onNode(action).fetchSemanticsNode().boundsInRoot.top-tag(list).fetchSemanticsNode().boundsInRoot.top
            val before=position()
            phase="bundle_details";ui.onNode(action).performClick();await(detail)
            tag(detail).performScrollToNode(hasText(title));ui.onNode(hasText(title) and hasAnyAncestor(hasTestTag(detail))).assertIsDisplayed()
            phase="comparison";val inside=hasAnyAncestor(hasTestTag(panel))
            val expected=listOf("Bundle price comparison","Bought separately · "+separate,"Bundle price · "+current,"You save · "+amount+" ("+pct+"% less)")
            for(value in expected) {
                val row=hasText(value) and inside
                tag(detail).performScrollToNode(row);ui.onNode(row).performScrollTo().assertIsDisplayed().assertHasNoClickAction()
            }
            ui.onAllNodes(hasClickAction() and inside).assertCountEquals(0);check(front())
            report("route=home_all_courses_exact_search_native_bundle selected_h1=true visible_comparison_labels=4 comparison_click_targets=0")

            phase="system_back";ins.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);await(list);check(front())
            // Measure before scrolling the list or re-entering the search.
            ui.onNode(action).assertIsDisplayed();val after=position();check(abs(after-before)<=3f)
            tag(list).performScrollToIndex(0);check(tag(field).fetchSemanticsNode().config[SemanticsProperties.EditableText].text==title)
            ui.onNodeWithText("1 results").assertExists();tag(list).performScrollToNode(selected);ui.onNode(selected).assertIsDisplayed()
            report("back=system exact_query_and_card=true coordinate_before_px="+before+" coordinate_after_px="+after+" no_external_handoff=true")
        } catch(t:Throwable) {
            // Print only the coarse phase, not raw web, activity or shell contents.
            throw AssertionError("Bundle comparison held at "+phase+" ("+t.javaClass.simpleName+")")
        }
    }
}


/** The same fixture-driven native catalog withdrawal journey on the actual Android test runtime.
 * Its source changes are synthetic and cannot affect the publisher or any learner account. */
@RunWith(AndroidJUnit4::class)
class BundleComparisonRefreshDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private fun report(line:String)=InstrumentationRegistry.getInstrumentation().sendStatus(2,
        Bundle().apply { putString("stream","BUNDLE-REFRESH "+line+"\n") })
    @Test fun synchronizedRefreshRemovesWithdrawnComparison() {
        BundleRefreshJourney(ui,::report).verifyWithdrawal(counterOnlyControl=false)
    }
}
