package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PublicBundleComparisonScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val f=BundleComparisonFixture
    private val detail="public-course-detail"
    private val panel="bundle-price-comparison"
    private val source=AtomicReference(f.html())
    private val reads=AtomicInteger()
    private val external=AtomicInteger()
    private fun node(tag:String)=ui.onNodeWithTag(tag)
    private fun await(tag:String)=ui.waitUntil(15000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
    private fun open(listed:PublicCourse=f.listing) {
        ui.setContent { StudyTheme(true) {
            PublicCourseCatalog({}, {external.incrementAndGet()},load={PublicCourseIndex(listOf(listed),emptyList())},
                loadDetail={url -> check(url==f.url);val parsed=PublicCourseDetails.parse(url,f.doc(source.get()));reads.incrementAndGet();parsed })
        } }
        await("public-course-search");node("public-course-list").performScrollToNode(hasText("View details"))
        ui.onNodeWithText("View details").performClick();await(detail)
        node(detail).performScrollToNode(hasText("Published price"))
    }
    private fun panelMissing():Boolean {
        // Always traverse the lazy list. A false negative from an off-screen item is not evidence.
        return try { node(detail).performScrollToNode(hasTestTag(panel));false } catch(e:AssertionError) {
            if(e.message.orEmpty().contains("No node found that matches") &&
                e.message.orEmpty().contains("in scrollable container")) true else throw e
        }
    }

    @Test fun selectedBundleShowsItsLabeledReadOnlyComparisonAndRefreshRemovesIt() {
        open()
        assertFalse("PUB07_SCOPED_COMPARISON_MISSING",panelMissing())
        val inside=hasAnyAncestor(hasTestTag(panel))
        for(s in listOf("Bundle price comparison","Bought separately · ৳১,২০০","Bundle price · ৳৩০০","You save · ৳৯০০ (৭৫% less)")) {
            ui.onNode(hasText(s) and inside).assertExists().assertHasNoClickAction()
        }
        ui.onAllNodes(hasClickAction() and inside).assertCountEquals(0)
        assertEquals(1,reads.get())
        source.set(f.html(sum=""));ui.onNodeWithContentDescription("Refresh").performClick()
        ui.waitUntil(15000){reads.get()==2};await(detail)
        assertTrue("Withdrawing only the labeled panel must clear the comparison",panelMissing())
        node(detail).performScrollToNode(hasText("Published price"));ui.onNodeWithText("৳৩০০").assertExists()
        assertEquals(0,external.get())
    }

    @Test fun correctDetailDoesNotShowComparisonForADisagreeingCatalogCard() {
        open(f.listing.copy(title="Stale catalog name"))
        assertTrue(panelMissing());node(detail).performScrollToNode(hasText("Published price"))
        ui.onNodeWithText("৳৩০০").assertExists();assertEquals(0,external.get())
    }
}
