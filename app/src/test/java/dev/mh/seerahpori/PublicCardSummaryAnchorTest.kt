package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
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
class PublicCardSummaryAnchorTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun expandingRealCardTextKeepsTheDisclosureAtTheSamePlaceRelativeToItsHeading() {
        val full="পাঠ সবার জন্য। ".repeat(25).trim()
        val course=PublicCourse(Site.CATALOG+"/sample","Sample","","","","",false,"",full)
        ui.setContent { StudyTheme(true) {
            var open by remember { mutableStateOf(false) }
            Column(Modifier.width(280.dp)) {
                Label(course.title,18,modifier=Modifier.testTag("heading"))
                PublicCardSummary(course,open) { open=!open }
            }
        } }
        val button=ui.onNodeWithTag("card-summary-toggle-sample")
        fun offset():Float=button.fetchSemanticsNode().boundsInRoot.top-ui.onNodeWithTag("heading").fetchSemanticsNode().boundsInRoot.top
        val before=offset()
        // Accessibility activation isolates layout from touch/IME/scroll timing.
        button.performSemanticsAction(SemanticsActions.OnClick)
        ui.onNodeWithTag("card-summary-sample").assertTextEquals(full)
        val after=offset()
        println("Disclosure offset from heading: compact="+before+"px; expanded="+after+"px")
        assertEquals("Disclosure moved relative to its heading: compact="+before+"px; expanded="+after+"px",before.toDouble(),after.toDouble(),1.0)
    }
}
