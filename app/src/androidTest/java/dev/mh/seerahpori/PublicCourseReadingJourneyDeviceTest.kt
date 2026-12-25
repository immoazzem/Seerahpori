package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PublicCourseReadingJourneyDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun guestReadsThePublishedOverviewAndEachInstructor() = ui.checkCourseReadingFromHome { ui.activity.onBackPressedDispatcher.onBackPressed() }
}
