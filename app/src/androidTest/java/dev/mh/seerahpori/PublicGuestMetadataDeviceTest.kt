package dev.mh.seerahpori

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * One guest-only emulator check for previously host-only HTTPS readers.
 * Uses the production bounded GET/parsers; no login, form starts, reader URLs,
 * media access, claim, enrollment, or checkout. Log only route-family outcomes.
 */
@RunWith(AndroidJUnit4::class)
class PublicGuestMetadataDeviceTest {
    @Test fun loadsPublicBookPolicyAndStudentServiceMetadata() {
        val failures=mutableListOf<String>()
        fun phase(label:String, verify:()->Unit) {
            try {
                verify()
                println("Guest metadata $label: OK")
            } catch (e:Exception) {
                // Do not print page contents, request details or exception messages.
                failures.add("$label: "+e.javaClass.simpleName)
            }
        }

        var books=emptyList<PublicBook>()
        phase("book catalog") {
            books=PublicBooks.list(PublicBooks.fetch(Site.BOOKS))
            check(books.isNotEmpty())
            check(books.all { it.title.isNotBlank() && PublicBookRoutes.detail(it.url)==it.url })
        }

        fun currentlyFree(price:String)=price.trim().equals("ফ্রি",true) ||
            price.trim().equals("Free",true)
        fun currentlyPaid(price:String)=price.startsWith("৳") &&
            price.drop(1).any { it in '1'..'9' || it in '১'..'৯' }
        listOf("paid book metadata" to ::currentlyPaid, "free book metadata" to ::currentlyFree).forEach { (label,kind) ->
            phase(label) {
                // Choose only a currently advertised product. Prices and catalog membership are live.
                val book=books.firstOrNull { kind(it.price) } ?: error("No matching public offer")
                val detail=PublicBooks.detail(book.url,PublicBooks.fetch(book.url))
                check(detail.url==book.url && detail.title.isNotBlank() && detail.formats.isNotEmpty())
                check(detail.prices.any { it.price.isNotBlank() })
                // The list and detail can legitimately advertise different format-specific prices.
                // Neither is an entitlement check or a transaction quote.
            }
        }

        phase("public practice setup") {
            val setup=PublicServices.practice(PublicServices.fetch(Site.QUIZ))
            check(setup.difficulties.size==4 && setup.lengths.size==3 && setup.warning.isNotBlank())
            check(setup.difficulties.count { it.defaultSelected }==1 && setup.lengths.count { it.defaultSelected }==1)
        }

        listOf("privacy policy" to Site.POLICY,"terms" to Site.TERMS,"refund policy" to Site.REFUND).forEach { (label,url) ->
            phase(label) {
                val policy=PublicServices.policy(url,PublicServices.fetch(url))
                check(policy.url==url && policy.title.isNotBlank() && policy.sections.isNotEmpty())
                check(policy.sections.all { it.title.isNotBlank() && it.lines.isNotEmpty() })
            }
        }

        listOf("workshops" to Site.WORKSHOPS,"gift offers" to Site.GIFT,
            "scholarship give" to Site.SCHOLARSHIP,"scholarship receive" to Site.SCHOLARSHIP_APPLY).forEach { (label,url) ->
            phase(label) {
                val result=PublicDiscovery.parse(url,PublicDiscovery.fetch(url))
                check(result.route==url && result.title.isNotBlank())
                // Production parser recognizes the currently published explicit workshop empty state;
                // an unfamiliar populated layout must still fail closed.
                if(url==Site.WORKSHOPS) check(result.notices.isNotEmpty() || result.cards.isNotEmpty())
                else check(result.cards.isNotEmpty() && result.cards.all { it.title.isNotBlank() && it.price.isNotBlank() })
            }
        }
        assertTrue("Public guest transport failed: "+failures.joinToString("; "),failures.isEmpty())
    }
}
