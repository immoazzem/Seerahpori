package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class FreeBookSummaryTest {
    companion object {
        private val f=PublicBookMetadataFixture
        val path=f.url.removePrefix(Site.ROOT)
        val offer="""<div class="book-buy"><p class="price-card__label">ই-বুক<!-- --> · <!-- -->মূল্য</p><div class="price-card__price"><span class="price-card__final">ফ্রি</span></div><div class="enroll"><a class="enroll__btn" href="$path/checkout?format=ebook">ফ্রিতে নিন</a></div></div>"""
        fun book(html:String=offer)=PublicBooks.detail(f.url,PublicBookTermsFixture.detail(html,""))
        val summary="""<main class="checkout"><a class="checkout__back" href="$path">Back</a><div class="checkout__grid"><section><form><input name="ignored"></form></section><aside class="checkout-summary" aria-labelledby="book-checkout-summary"><h2 id="book-checkout-summary">অর্ডারের বিবরণ</h2><div class="checkout-summary__course"><span><span class="checkout-summary__name">${f.title}</span><span class="book-summary__meta">ই-বুক<!-- --> · <!-- -->Author</span></span></div><dl class="checkout-summary__rows"><div><dt>বইয়ের মূল্য</dt><dd>৳<!-- -->৫০</dd></div><div><dt>ছাড়<!-- --> (<!-- -->১০০<!-- -->%)</dt><dd>-৳<!-- -->৫০</dd></div><div class="checkout-summary__total"><dt>মোট</dt><dd>ফ্রি</dd></div></dl></aside></div></main>"""
    }
    @Test fun onlyAnExplicitFreeEbookForThisCurrentBookIsEligible() {
        assertTrue(book().prices.single().freeSummary)
        for(bad in listOf(offer.replace("ফ্রি</span>","৳১০</span>"),offer.replace("ই-বুক","ছাপা বই"),
          offer.replace("?format=ebook","?format=print"),offer.replace(path+"/checkout","/books/unrelated/checkout"),
          offer.replace("href=","hidden href="),offer.replace("ফ্রিতে নিন","কিনুন"))) {
            assertFalse(book(bad).prices.single().freeSummary)
        }
    }
    @Test fun readsOnlyConfirmedFreeSummaryForDisplayedTitle() {
        assertEquals(FreeBookAmounts("৳৫০","-৳৫০","ফ্রি"),FreeBookSummary.parse(book(),Jsoup.parse(summary)))
    }
    @Test fun mismatchedOrWithdrawnSummaryNeverTurnsIntoAFreeQuote() {
        for(s in listOf(summary.replace("href=\"$path\"","href=\"/books/other\""),summary.replace(f.title,"Wrong title"),
            summary.replace("ই-বুক","ছাপা বই"),summary.replace("<aside ","<aside hidden "),summary.replace("১০০","৫০"),
            summary.replace("-৳","৳"),summary.replace("<dd>ফ্রি","<dd>৳১"),summary.replace("<dl ","<dl hidden "),
            summary.replace("</dl>","<div><dt>ফি</dt><dd>৳১</dd></div></dl>"))) {
            assertNull(FreeBookSummary.parse(book(),Jsoup.parse(s)))
        }
        assertNull(FreeBookSummary.parse(book(offer+offer),Jsoup.parse(summary)))
    }
}
