package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class SignedInGiftCatalogTest {
    private val url=SignedInGiftFixture.url
    @Test fun exposesOnlyExactGiftLandingNotAnonymousOrPurchaseDestinations() {
        assertTrue("No native signed-in gift landing",StudyRoutes.allowed(url))
        assertTrue("No private gift read route",StudentServices.allowed(url))
        for(bad in listOf(Site.GIFT,url+"/checkout",url+"?offer=fixture",url+"#send",url+"/",url.replace("https://","http://"),
            url.replace("www.seerahpori.com","example.invalid"))) {
            assertFalse(StudentServices.allowed(bad)); assertFalse(StudyRoutes.allowed(bad))
        }
    }
    @Test fun nativePreviewContainsTheOffersNotSenderOrActionValues() {
        val view=runCatching { StudentServices.parse(url,SignedInGiftFixture.doc()) }.getOrNull()
        assertTrue("Signed-in offers are absent",view!=null && view !is UnverifiedStudentService)
        assertEquals(url,view!!.url)
        assertFalse(view.toString().contains("synthetic-"))
        assertFalse(view.toString().contains("ignored-fixture"))
    }
    @Test fun changedAccountDoesNotAcceptTheOldCatalogResponse() {
        var current=true
        var fetched=0
        assertThrows(SignInNeeded::class.java) {
            StudentServices.load(url,{current}) { route -> assertEquals(url,route); fetched++;current=false;SignedInGiftFixture.doc() }
        }
        assertEquals(1,fetched)
    }
    @Test fun rejectsUnknownComposerInsteadOfReadingContactFields() {
        val doc=SignedInGiftFixture.doc()
        doc.selectFirst("form")!!.append("<textarea name='message'>Synthetic private message</textarea>")
        val result=runCatching { StudentServices.parse(url,doc) }.getOrNull()
        assertEquals(UnverifiedStudentService(url),result)
    }

    @Test fun currentAndCrossedOutPricesStaySeparateInProviderOrder() {
        val view=StudentServices.parse(url,SignedInGiftFixture.doc()) as SignedInGiftCatalog
        assertEquals("উপহার",view.title)
        assertEquals(SignedInGiftFixture.step,view.choiceLabel)
        assertEquals(listOf(
            GiftChoice("কোর্স","Fixture course A","৳৪২০","৳৬৭০"),
            GiftChoice("কোর্স","Fixture course B","৳৫১০",null)),view.choices)
        val modified=SignedInGiftFixture.doc().also { it.select("button strong").first()!!.text("Changed course") }
        assertEquals("Changed course",(StudentServices.parse(url,modified) as SignedInGiftCatalog).choices.first().title)
    }
    @Test fun staleOrUnexpectedComposerIsNeverRepresentedAsAnEmptyOrAvailableGiftList() {
        val variants=listOf<(org.jsoup.nodes.Document)->Unit>(
            { it.select("button").remove() },
            { it.select("button").first()!!.attr("aria-checked","true") },
            { it.select("button").last()!!.attr("type","submit") },
            { it.select("button").first()!!.attr("disabled","") },
            { it.select("button").last()!!.attr("aria-disabled","true") },
            { it.select("main").attr("hidden","") },
            { it.select("button").last()!!.attr("aria-hidden","true") },
            { it.select("del").attr("hidden","") },
            { it.select("button strong").last()!!.text("Fixture course A") },
            { it.select("div[role]").attr("aria-label","Other step") },
            { it.select("form").first()!!.append("<p>Fixture gift already pending</p>") },
            { it.select("button small").first()!!.text("Fixture unknown type") },
            { it.select(".gift-quick__info > span").first()!!.text("Price not confirmed") },
            { it.select("strong").first()!!.append("<span>Unrelated additional title</span>") },
            { it.select("button").first()!!.append("<a href='/checkout'>Continue</a>") },
            { it.select("header").first()!!.append("<button>Continue</button>") },
        )
        variants.forEachIndexed { i,alter -> val d=SignedInGiftFixture.doc().also(alter)
            assertEquals("variant $i",UnverifiedStudentService(url),StudentServices.parse(url,d))
        }
    }
    @Test fun expiredAndSignedOutRequestsNeverProduceOffers() {
        var reads=0
        assertThrows(SignInNeeded::class.java) { StudentServices.load(url,{false}) { reads++;SignedInGiftFixture.doc() } }
        assertEquals(0,reads)
        assertThrows(SignInNeeded::class.java) {
            StudentServices.parse(url,Jsoup.parse("<h1 id='login-page-title'>Sign in</h1>"))
        }
    }
}
