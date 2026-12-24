package dev.mh.seerahpori

import org.jsoup.nodes.Element
import java.net.URI

enum class SupportChannel { Dial, WhatsApp }
data class PublicSupportAction(val channel:SupportChannel,val url:String)

/** Only the matching provider-published hotline controls in the public Support Team section. */
object PublicSupportRoutes {
    private val dial=Regex("tel:\\+([1-9][0-9]{7,14})")
    private val chat=Regex("https://api\\.whatsapp\\.com/send/\\?phone=([1-9][0-9]{7,14})")
    private val digits=Regex("[1-9][0-9]{7,14}")
    private val encodedPhone=Regex("%2[Bb]([1-9][0-9]{7,14})")

    fun valid(action:PublicSupportAction):Boolean = when(action.channel) {
        SupportChannel.Dial -> dial.matches(action.url)
        SupportChannel.WhatsApp -> chat.matches(action.url)
    }

    private fun publishedChat(raw:String,expected:String):String? {
        val u=runCatching { URI(raw) }.getOrNull() ?: return null
        if(u.scheme!="https" || u.rawAuthority!="api.whatsapp.com" ||
            u.rawPath!="/send/" || u.rawFragment!=null) return null
        val pairs=u.rawQuery?.split('&')?.map { it.substringBefore('=') to it.substringAfter('=',"") }
            ?: return null
        if(pairs.map { it.first }.distinct().size!=pairs.size) return null
        val params=pairs.toMap()
        if(params.keys.any { it !in setOf("phone","text","type","app_absent") } ||
            params["text"].orEmpty().isNotEmpty() || params["type"]!="phone_number" ||
            params["app_absent"]!="0") return null
        val phone=params["phone"] ?: return null
        val number=encodedPhone.matchEntire(phone)?.groupValues?.get(1)
            ?: phone.takeIf { digits.matches(it) } ?: return null
        if(number!=expected) return null
        // No draft or navigation parameters are forwarded.
        return "https://api.whatsapp.com/send/?phone="+number
    }

    fun actions(main:Element):List<PublicSupportAction> {
        val section=main.select("section.contact-cta").singleOrNull() ?: return emptyList()
        val hotline=section.select("a.contact-cta__value[href]").mapNotNull {
            dial.matchEntire(it.attr("href"))?.groupValues?.get(1)
        }.distinct().singleOrNull() ?: return emptyList()
        val result=mutableListOf<PublicSupportAction>()
        section.select("a.contact-cta__call[href]").singleOrNull()?.attr("href")?.let { raw ->
            if(dial.matchEntire(raw)?.groupValues?.get(1)==hotline)
                result.add(PublicSupportAction(SupportChannel.Dial,raw))
        }
        section.select("a.contact-cta__btn[href]").singleOrNull()?.attr("href")?.let { raw ->
            publishedChat(raw,hotline)?.let { result.add(PublicSupportAction(SupportChannel.WhatsApp,it)) }
        }
        return result
    }
}
