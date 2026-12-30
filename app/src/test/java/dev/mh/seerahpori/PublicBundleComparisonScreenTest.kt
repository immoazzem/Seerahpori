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
class PublicBundleComparisonScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private fun probe()=BundleRefreshJourney(ui) { println("PUB07-REFRESH "+it) }

    @Test fun selectedBundleShowsItsLabeledReadOnlyComparisonAndRefreshRemovesIt() {
        probe().verifyWithdrawal(counterOnlyControl=false)
    }
    @Test fun exactCounterOnlyControlRecordsBeforeAnyUiSynchronization() {
        probe().verifyWithdrawal(counterOnlyControl=true)
    }
    @Test fun correctDetailDoesNotShowComparisonForADisagreeingCatalogCard() {
        probe().verifyDisagreeingCard()
    }
}
