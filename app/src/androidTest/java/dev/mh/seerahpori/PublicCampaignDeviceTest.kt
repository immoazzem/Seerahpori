package dev.mh.seerahpori

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Published metadata over anonymous Android HTTPS. No account, coupon validation, checkout, play or claim. */
@RunWith(AndroidJUnit4::class)
class PublicCampaignDeviceTest {
    @Test fun readsOfficialCampaignAndSeparatesExpiredOrUnverifiedPrices() {
        val info=PublicCampaign.fetch()
        assertTrue(info.title.isNotBlank())
        assertTrue(info.introduction.isNotBlank())
        val now=info.currentTime()
        when(info.state(now)) {
            CampaignState.LISTED -> { assertNotNull(info.deadline); assertNotNull(info.priceAt(now)) }
            else -> assertNull(info.priceAt(now))
        }
    }
}
