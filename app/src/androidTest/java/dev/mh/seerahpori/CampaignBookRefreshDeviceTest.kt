package dev.mh.seerahpori

import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CampaignBookRefreshDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun withdrawnPublicationDisappearsOnAnActualAndroidRefreshTap() {
        assertNotSame(Looper.getMainLooper().thread,Thread.currentThread())
        checkCampaignBookRefresh(ui)
        InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply { putString("stream",
            "Campaign book withdrawal: on a real API 35 UI tap, the third controlled response removed the already-visible public description and detail pane. No destination opened.\n") })
    }
}

