package dev.mh.seerahpori

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The oracle is the publisher's public card HTML, not Android's card parser. No account or media. */
@RunWith(AndroidJUnit4::class)
class PublicCardSummaryDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private data class Published(val slug:String,val title:String,val description:String,val price:String,val original:String,val offer:String,val bundle:Boolean,val category:String?)
    @Test fun guestReadsPublisherSummariesBeforeOpeningDetailsAndReturnsToTheSameSearch() {
        val catalog=PublicCourses.fetch(Site.CATALOG)
        val published=catalog.select("main section.courses article.course-card").map { row ->
            val isBundle=row.hasClass("bundle-card")
            val link=row.select(if(isBundle) "a.course-card__link" else ".course-card__title a").single().absUrl("href")
            Published(link.substringAfterLast("/"),row.select(".course-card__title").single().text(),
                row.select(".course-card__body > p.course-card__desc").single().text(),
                row.select(".course-card__final").single().text(),
                row.selectFirst(".course-card__original")?.text().orEmpty(),
                row.selectFirst(if(isBundle) ".bundle-card__save" else ".course-card__badge")?.text().orEmpty(),isBundle,
                row.selectFirst(".course-card__category[href]")?.absUrl("href"))
        }
        // A changed publisher inventory is a new live fixture, not a passing proof for fewer cards.
        assertTrue("Expected to qualify at least three public ordinary cards",published.count { !it.bundle }>=3)
        assertTrue("No separately identified bundle to qualify",published.any { it.bundle })
        assertTrue(published.all { it.description.isNotBlank() && it.price.isNotBlank() })
        fun await(t:String)=ui.waitUntil(35000){ui.onAllNodesWithTag(t).fetchSemanticsNodes().isNotEmpty()}
        fun list()=ui.onNodeWithTag("public-course-list")
        fun query(title:String)=title.substringBeforeLast(' ',title)
        fun search(title:String) {
            list().performScrollToIndex(0)
            ui.onNodeWithTag("public-course-search").performTextReplacement(query(title))
        }
        fun tapDisclosure(row:Published,from:String,to:String) {
            val tag="card-summary-toggle-"+row.slug
            val button=ui.onNodeWithTag(tag)
            button.performScrollTo().assertIsDisplayed().assertIsEnabled().assertHasClickAction()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,from))
            fun composeRoot(view:android.view.View):android.view.View? {
                if(view is androidx.compose.ui.node.RootForTest) return view
                if(view is android.view.ViewGroup) for(i in 0 until view.childCount)
                    composeRoot(view.getChildAt(i))?.let { return it }
                return null
            }
            var stable:android.graphics.Rect?=null; var since=0L; var ime:Boolean?=null; var lastProbe="no focused window"
            try { ui.waitUntil(4000) {
                val b=button.fetchSemanticsNode().boundsInRoot
                var target:android.graphics.Rect?=null
                ui.activityRule.scenario.onActivity { a ->
                    val decor=a.window.decorView
                    ime=decor.rootWindowInsets?.isVisible(android.view.WindowInsets.Type.ime())
                    val root=composeRoot(decor)
                    if(a.hasWindowFocus() && root!=null) {
                        val pos=IntArray(2);root.getLocationOnScreen(pos)
                        val box=android.graphics.Rect(pos[0]+b.left.toInt(),pos[1]+b.top.toInt(),
                            pos[0]+b.right.toInt(),pos[1]+b.bottom.toInt())
                        val frame=android.graphics.Rect();decor.getWindowVisibleDisplayFrame(frame)
                        lastProbe="box="+box.toShortString()+" frame="+frame.toShortString()+" IME="+ime
                        val minimum=46*a.resources.displayMetrics.density
                        if(box.height()>=minimum && box.width()>=minimum && frame.contains(box)) target=box
                    }
                }
                val now=android.os.SystemClock.elapsedRealtime()
                if(target==null || stable!=target) { stable=target; since=now }
                target!=null && now-since>=250
            } } catch(t:Throwable) { throw AssertionError("Disclosure never settled visibly: "+lastProbe,t) }
            val box=checkNotNull(stable)
            val inst=InstrumentationRegistry.getInstrumentation()
            inst.sendStatus(2,android.os.Bundle().apply {
                putString("stream","Catalog disclosure "+row.slug+": "+from+"; settled focused screen bounds "+
                    box.toShortString()+"; IME="+ime+"\n")
            })
            // One screen-coordinate touch (no semantics callback or second attempt).
            val down=android.os.SystemClock.uptimeMillis()
            fun event(action:Int) {
                val e=android.view.MotionEvent.obtain(down,android.os.SystemClock.uptimeMillis(),action,
                    box.exactCenterX(),box.exactCenterY(),0)
                e.source=android.view.InputDevice.SOURCE_TOUCHSCREEN
                try { inst.sendPointerSync(e) } finally { e.recycle() }
            }
            event(android.view.MotionEvent.ACTION_DOWN); android.os.SystemClock.sleep(45); event(android.view.MotionEvent.ACTION_UP)
            try { ui.waitUntil(2500) { ui.onAllNodes(hasTestTag(tag) and
                SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,to)).fetchSemanticsNodes().size==1 } }
            catch(t:Throwable) { throw AssertionError("Single physical disclosure tap did not reach "+to+" from "+from+"; "+lastProbe,t) }
        }
        fun read(row:Published) {
            val list=list()
            val which=hasTestTag("card-summary-"+row.slug)
            list.performScrollToNode(hasText(row.title))
            ui.onNodeWithText(row.title).assertExists()
            // Fail at the absent card description on baseline, not an unavailable publisher row.
            list.performScrollToNode(which)
            val short=ui.onNode(which).fetchSemanticsNode().config[SemanticsProperties.Text].single().text
            val toggle=ui.onNodeWithTag("card-summary-toggle-"+row.slug)
            if(short!=row.description) {
                assertTrue("Not a publisher prefix",short.endsWith("…") && row.description.startsWith(short.dropLast(1)))
                tapDisclosure(row,"Collapsed","Expanded")
                ui.onNode(which).assertTextEquals(row.description)
                tapDisclosure(row,"Expanded","Collapsed")
                ui.onNode(which).assertTextEquals(short)
            } else toggle.assertDoesNotExist()
            val commercial=listOfNotNull(row.price,
                row.original.takeIf { it.isNotEmpty() }?.let { "Previous price · "+it },
                row.offer.takeIf { it.isNotEmpty() })
            commercial.forEach { label -> list.performScrollToNode(hasText(label)); ui.onNodeWithText(label).assertExists() }
        }
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"))
        ui.onNodeWithText("All courses").performClick(); await("public-course-search")
        published.forEach { row -> search(row.title); read(row) }
        val sample=published.first { !it.bundle && it.category!=null && it.description.length>160 }
        search(sample.title)
        list().performScrollToNode(hasTestTag("card-summary-toggle-"+sample.slug))
        tapDisclosure(sample,"Collapsed","Expanded")
        list().performScrollToNode(hasText("View details")); ui.onNodeWithText("View details").performScrollTo().performClick()
        await("public-course-detail")
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        await("public-course-list")
        list().performScrollToIndex(0); ui.onNodeWithTag("public-course-search").assertTextContains(query(sample.title))
        list().performScrollToNode(hasTestTag("card-summary-"+sample.slug))
        ui.onNodeWithTag("card-summary-"+sample.slug).assertTextEquals(sample.description)
        list().performScrollToIndex(0)
        val chip="course-filter-"+checkNotNull(sample.category).substringAfter("category=")
        ui.onNodeWithTag("course-category-nav").performScrollToNode(hasTestTag(chip))
        ui.onNodeWithTag(chip).performClick()
        ui.waitUntil(35000) { ui.onAllNodes(hasTestTag(chip) and isSelected()).fetchSemanticsNodes().isNotEmpty() }
        search(sample.title); read(sample)
        InstrumentationRegistry.getInstrumentation().sendStatus(2,android.os.Bundle().apply {
            putString("stream","Live catalog summaries: "+published.count { !it.bundle }+" ordinary / "+published.count { it.bundle }+
                " bundle(s), exact expanded text, compact prefix, current/previous prices and offers, detail Back and published category checked.\n")
        })
    }
}
