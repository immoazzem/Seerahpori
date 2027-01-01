package dev.mh.seerahpori

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

/** No account session: only the two deliberately chosen public paths are exercised. */
@RunWith(AndroidJUnit4::class)
class LiveAnonymousBundleGate {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val host="https://www.seerahpori.com"
    private val bundle="/bundles/quran-shikhi-bundle"
    private val ordinary="/courses/quran-shikhi"
    private fun witness(path:String):Document {
        check(path in listOf(bundle,bundle+"/checkout",ordinary,ordinary+"/checkout"))
        val url=host+path
        val res=Jsoup.connect(url).userAgent("Seerahpori anonymous read-only QA")
            .header("Cache-Control","no-cache").followRedirects(false).timeout(18000).maxBodySize(2*1024*1024).execute()
        check(res.statusCode()==200 && res.url().toString()==url && res.contentType()?.startsWith("text/html")==true)
        Log.i("LiveBundleGate","Anonymous GET "+path+" HTTP 200 UTC-ms="+System.currentTimeMillis())
        return res.parse()
    }
    private fun waitFor(m:SemanticsMatcher) { ui.waitUntil(40000) { ui.onAllNodes(m).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty() } }
    @Test fun guestReadsBothPublisherGuidesAndReturnsHome() {
        val external=AtomicInteger()
        ui.setContent { StudyTheme(true) {
            Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.incrementAndGet()},{},{_,_->},{})
        } }
        for(path in listOf(bundle,ordinary)) {
            val parent=witness(path)
            val action=parent.select("aside.course-aside .price-card a.enroll__btn").single()
            check(action.absUrl("href")==host+path+"/checkout")
            val page=witness(path+"/checkout")
            check(page.select("main.checkout a.checkout__back").single().absUrl("href")==host+path)
            val title=page.select("aside.checkout-summary .checkout-summary__name").single().text()
            check(title.isNotBlank() && parent.select("h1").any { it.text()==title })
            val amounts=if(path==bundle) {
                val rows=page.select("aside.checkout-summary dl.checkout-summary__rows > div")
                check(rows.size==3 && rows.first()!!.select("dt").text()=="বান্ডেলের মূল্য" && rows.last()!!.select("dt").text()=="মোট পরিশোধ")
                rows.map { it.select("dd").single().text() }.also { check(it[0].startsWith("৳") && it[1].startsWith("-৳") && it[2].startsWith("৳")) }
            } else {
                val hints=page.select("section.checkout-card p.checkout-field__hint").map { it.text() }
                check(hints.contains(CourseEnrollmentGuide.phone) && hints.contains(CourseEnrollmentGuide.abroad))
                emptyList()
            }
            ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"))
            ui.onNodeWithText("All courses").performClick()
            waitFor(hasTestTag("public-course-list"))
            ui.onNodeWithTag("public-course-list").performScrollToKey(host+path)
            val item=ui.onNodeWithText(title).fetchSemanticsNode()
            val actions=ui.onAllNodes(hasText("View details") and hasClickAction())
            val candidates=actions.fetchSemanticsNodes()
            // Find exactly one details action in the smallest shared subtree below the list.
            var card=item.parent
            var index:Int?=null
            val listId=ui.onNodeWithTag("public-course-list").fetchSemanticsNode().id
            while(card!=null && card.id!=listId) {
                val id=card.id
                val matches=candidates.indices.filter { n -> generateSequence(candidates[n]) { it.parent }.any { it.id==id } }
                if(matches.isNotEmpty()) { index=matches.single();break }
                card=card.parent
            }
            actions[checkNotNull(index)].performScrollTo().performClick()
            waitFor(hasTestTag("public-course-detail"))
            val tag=if(path==bundle) "bundle-order-summary" else "course-access-guide"
            ui.onNodeWithTag("public-course-detail").performScrollToNode(hasTestTag(tag))
            ui.onNodeWithTag(tag).performClick()
            val expected=if(path==bundle) listOf("Bundle price: "+amounts[0],"Discount: "+amounts[1],"Published total: "+amounts[2]) else listOf(
                "Use your mobile number to sign in later. If an account already uses that number, the course is added to that account.",
                "Outside Bangladesh, the publisher asks you to provide your email and use it to sign in.")
            waitFor(hasText(expected.last()))
            expected.forEach { ui.onNodeWithText(it).assertExists() }
            ui.onAllNodes(hasSetTextAction()).assertCountEquals(0)
            ui.onNodeWithText("Close").performClick()
            ui.onNodeWithContentDescription("Back").performClick();waitFor(hasTestTag("public-course-list"))
            ui.onNodeWithContentDescription("Back").performClick();waitFor(hasTestTag("home-list"))
            assertEquals(0,external.get())
            Log.i("LiveBundleGate","VERIFIED public route="+path+" rows="+expected.size+" back=catalog/home external=0")
        }
    }
}
