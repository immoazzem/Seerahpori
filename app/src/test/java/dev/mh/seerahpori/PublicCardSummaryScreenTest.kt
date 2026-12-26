package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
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
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PublicCardSummaryScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun revisedAndWithdrawnCopyNeverSurvivesRefreshAndDisclosureDoesNotOpenDetails() {
        val original=("একসাথে জানতে পারি। ".repeat(14))+"প্রথম প্রকাশনা।"
        val replacement="A short replacement from the same catalog."
        val field=AtomicReference("<p class='course-card__desc'>$original</p>")
        val reads=mutableListOf<String>()
        ui.setContent { StudyTheme(true) {
            PublicCourseCatalog({error("Exited catalog")},{error("An external destination was opened")},load={ url ->
                require(url==Site.CATALOG)
                val page=Jsoup.parse("""<main><section class="courses"><nav class="course-filters">
                    <a class="course-filter is-active" aria-current="page" href="/courses">All<span class="course-filter__count">1</span></a>
                    </nav><article class="course-card"><div class="course-card__body">
                    <h2 class="course-card__title"><a href="/courses/sample">Sample</a></h2>""" +
                    field.get()+"""<span class="course-card__final">৳৫০০</span></div></article></section></main>""",url)
                PublicCourseCategories.parse(url,page)
            },loadDetail={ url -> synchronized(reads) { reads+=url }; error("Expanded a summary by opening detail") })
        } }
        val tag="card-summary-sample"
        val toggle=ui.onNodeWithTag("card-summary-toggle-sample")
        fun await(tag:String)=ui.waitUntil(15000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        fun refreshed(text:String)=ui.waitUntil(15000){ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()}
        await(tag)
        val initial=ui.onNodeWithTag(tag).fetchSemanticsNode().config[SemanticsProperties.Text].single().text
        assertNotEquals(original,initial); assertTrue(initial.endsWith("…") && original.startsWith(initial.dropLast(1)))
        toggle.assertHasClickAction().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Collapsed"))
        toggle.performScrollTo().performClick(); ui.onNodeWithTag(tag).assertTextEquals(original)
        toggle.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Expanded"))
        field.set("<p class='course-card__desc'>$replacement</p>")
        ui.onNodeWithContentDescription("Refresh").performClick()
        refreshed(replacement); ui.onNodeWithText(original).assertDoesNotExist(); toggle.assertDoesNotExist()
        field.set(""); ui.onNodeWithContentDescription("Refresh").performClick()
        ui.waitUntil(15000) { ui.onAllNodesWithTag("public-course-search").fetchSemanticsNodes().isNotEmpty() &&
            ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty() }
        ui.onNodeWithText("৳৫০০").assertExists(); toggle.assertDoesNotExist(); assertTrue(reads.isEmpty())
    }
}
