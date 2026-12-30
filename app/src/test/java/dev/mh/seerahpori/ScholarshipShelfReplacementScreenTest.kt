package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScholarshipShelfReplacementScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun onlyFreshStepsForThisShelfSurviveTabAndSourceChanges() = ui.checkScholarshipStepReplacement()
    // Fresh activity per test. The witness above never recovers from a timeout and shares no
    // callbacks/state with this diagnostic control.
    @Test fun historicalCounterGateWitness() = ui.checkScholarshipStepReplacement(historicalFirstGate=true)
}
