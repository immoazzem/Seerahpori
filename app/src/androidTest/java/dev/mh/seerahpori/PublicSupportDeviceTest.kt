package dev.mh.seerahpori

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Read the public homepage and construct the intents without dispatching either. */
@RunWith(AndroidJUnit4::class)
class PublicSupportDeviceTest {
    @Test fun verifiesPublishedSupportDestinationsWithoutContactingAnyone() {
        val actions=PublicHelp.parse(PublicHelp.fetch()).support
        assertEquals(setOf(SupportChannel.Dial,SupportChannel.WhatsApp),actions.map { it.channel }.toSet())
        val dial=checkNotNull(PublicSupportIntents.target(actions.single { it.channel==SupportChannel.Dial }))
        val chat=checkNotNull(PublicSupportIntents.target(actions.single { it.channel==SupportChannel.WhatsApp }))
        assertTrue(dial.action==Intent.ACTION_DIAL && chat.action==Intent.ACTION_VIEW)
        assertTrue(dial.dataString?.removePrefix("tel:+")==chat.data?.getQueryParameter("phone"))
        assertNull(chat.data?.getQueryParameter("text"))
        assertNull(dial.extras)
        assertNull(chat.extras)
    }
}
