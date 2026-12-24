package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicSupportRoutesTest {
    private val phone="8801234567890"
    private val validChat="https://api.whatsapp.com/send/?phone=%2B$phone&text&type=phone_number&app_absent=0"
    private fun parse(chat:String=validChat,call:String="tel:+$phone",hotlines:String="<a class='contact-cta__value' href='tel:+$phone'>Hotline</a>",extra:String="")=
        PublicHelp.parse(Jsoup.parse("""<main>
            <section class='contact-cta'>$hotlines
            <a class='contact-cta__call' href='$call'>Call</a>
            <a class='contact-cta__btn' href='${chat.replace("&","&amp;")}'>Chat</a></section>$extra
            </main>""")).support
    @Test fun onlyMatchingOfficialSectionLinksProduceRecipientOnlyActions() {
        val actions=parse(extra="<footer><a href='tel:+8809999999999'>Unrelated number</a></footer>")
        assertEquals(listOf(PublicSupportAction(SupportChannel.Dial,"tel:+$phone"),
            PublicSupportAction(SupportChannel.WhatsApp,"https://api.whatsapp.com/send/?phone=$phone")),actions)
        assertTrue(actions.all(PublicSupportRoutes::valid))
    }
    @Test fun malformedOrDifferentChatDestinationsAreOmitted() {
        listOf(validChat.replace("api.whatsapp.com","example.invalid"),
            validChat.replace("api.whatsapp.com","api.whatsapp.com.example.invalid"),
            validChat.replace("api.whatsapp.com","name@api.whatsapp.com"),
            validChat.replace("api.whatsapp.com","api.whatsapp.com:443"),
            validChat.replace("%2B$phone","%2B8809999999999"),
            validChat.replace("&text&","&text=hello&"),validChat+"&phone=8809999999999",
            validChat+"&next=other",validChat+"#fragment").forEach { bad ->
            assertEquals(listOf(SupportChannel.Dial),parse(chat=bad).map { it.channel })
        }
    }
    @Test fun mismatchedDialAndAmbiguousHotlineCannotOpenAContact() {
        assertEquals(listOf(SupportChannel.WhatsApp),parse(call="tel:+8809999999999").map { it.channel })
        assertEquals(listOf(SupportChannel.WhatsApp),parse(call="tel:+$phone;ext=123").map { it.channel })
        assertTrue(parse(hotlines="<a class='contact-cta__value' href='tel:+$phone'>One</a><a class='contact-cta__value' href='tel:+8809999999999'>Two</a>").isEmpty())
    }
}
