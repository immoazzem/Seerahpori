package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PublicRelatedBundleJourneyDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun guestOpensAdvertisedBundleFromACategoryAndReturnsToTheSameCourse() = ui.checkPublicRelatedBundleJourney { ui.activity.onBackPressedDispatcher.onBackPressed() }
}
