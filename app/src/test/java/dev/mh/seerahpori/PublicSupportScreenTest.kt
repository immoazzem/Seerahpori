package dev.mh.seerahpori

import androidx.activity.ComponentActivity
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PublicSupportScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val html="""<main><section class="contact-cta">
        <a class="contact-cta__btn" href="https://api.whatsapp.com/send/?phone=%2B8801234567890&amp;text&amp;type=phone_number&amp;app_absent=0">Message</a>
        <a class="contact-cta__call" href="tel:+8801234567890">Call</a>
        <a class="contact-cta__value" href="tel:+8801234567890">Hotline</a>
        <address class="contact-cta__address">Synthetic office</address>
        </section></main>"""
    @Test fun officialSupportControlsAreAvailableWithoutLeavingNativeHelp() {
        val external=mutableListOf<String>()
        val selected=mutableListOf<PublicSupportAction>()
        ui.setContent { StudyTheme(true) {
            PublicHelpPage({}, {external.add(it)}, {selected.add(it); true}) { PublicHelp.parse(Jsoup.parse(html)) }
        } }
        ui.waitUntil(15000) { ui.onAllNodesWithText("Official contact").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Call support").assertExists()
        ui.onNodeWithText("WhatsApp support").assertExists()
        ui.runOnIdle { assertTrue(external.isEmpty()); assertTrue(selected.isEmpty()) }
        ui.onNodeWithText("Call support").performClick()
        ui.onNodeWithText("WhatsApp support").performClick()
        ui.runOnIdle {
            assertEquals(listOf(PublicSupportAction(SupportChannel.Dial,"tel:+8801234567890"),
                PublicSupportAction(SupportChannel.WhatsApp,"https://api.whatsapp.com/send/?phone=8801234567890")),selected)
            assertTrue(external.isEmpty())
        }
    }
    @Test fun missingContactHandlerKeepsTheOfficialSiteFallback() {
        val external=mutableListOf<String>()
        ui.setContent { StudyTheme(true) {
            PublicHelpPage({}, {external.add(it)}, {false}) { PublicHelp.parse(Jsoup.parse(html)) }
        } }
        ui.waitUntil(15000) { ui.onAllNodesWithText("Official contact").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Call support").performClick()
        ui.onNodeWithText("No compatible app found. You can use the official site.").assertExists()
        ui.runOnIdle { assertTrue(external.isEmpty()) }
        ui.onNodeWithText("Open official site ↗").performClick()
        ui.runOnIdle { assertEquals(listOf(PublicHelp.ROOT),external) }
    }
}
