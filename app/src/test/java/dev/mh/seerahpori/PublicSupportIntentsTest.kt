package dev.mh.seerahpori

import android.content.ActivityNotFoundException
import android.content.Intent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class PublicSupportIntentsTest {
    private val dial=PublicSupportAction(SupportChannel.Dial,"tel:+8801234567890")
    private val chat=PublicSupportAction(SupportChannel.WhatsApp,"https://api.whatsapp.com/send/?phone=8801234567890")
    @Test fun dialAndChatEachUseExplicitChooserWithoutAnyMessageOrCallAction() {
        listOf(dial to Intent.ACTION_DIAL, chat to Intent.ACTION_VIEW).forEach { (action,expected) ->
            var launched:Intent?=null
            assertTrue(PublicSupportIntents.open(action,"Choose support app",{ it.action==expected },{ launched=it }))
            val chooser=checkNotNull(launched)
            assertEquals(Intent.ACTION_CHOOSER,chooser.action)
            val target=checkNotNull(chooser.getParcelableExtra(Intent.EXTRA_INTENT,Intent::class.java))
            assertEquals(expected,target.action)
            assertEquals(action.url,target.dataString)
            assertNull(target.extras)
        }
    }
    @Test fun noHandlerOrRejectedLaunchDoesNotSendAnything() {
        var starts=0
        assertFalse(PublicSupportIntents.open(dial,"Choose",{false},{starts++}))
        assertEquals(0,starts)
        assertFalse(PublicSupportIntents.open(chat,"Choose",{true},{throw ActivityNotFoundException()}))
        val bad=chat.copy(url=chat.url+"&text=unsolicited")
        assertFalse(PublicSupportIntents.open(bad,"Choose",{true},{starts++}))
        assertEquals(0,starts)
    }
}
