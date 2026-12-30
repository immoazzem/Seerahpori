package dev.mh.seerahpori

import org.jsoup.nodes.Document
import org.junit.Assert.*
import org.junit.Test

class PublicBundleComparisonTest {
    private val f=BundleComparisonFixture
    private fun read(doc:Document=f.doc(),url:String=f.url,title:String=f.title)=PublicBundleComparison.read(url,doc,title)
    private fun omitted(label:String,change:(Document)->Unit) {
        val doc=f.doc();change(doc);assertNull(label,read(doc))
    }

    @Test fun readsOnlyPublishedSeparateBundleSavingAndPercentWithSplitTextComments() {
        val value=read()
        assertNotNull("The complete published comparison is missing",value)
        value!!
        assertEquals(listOf("৳১,২০০","৳৩০০","৳৯০০","৭৫"),listOf(value.separately,value.bundlePrice,value.saving,value.percent))
        assertTrue(value.agrees(f.listing));assertEquals(f.title,value.title);assertEquals(f.url,value.url)
    }

    @Test fun acceptsANewInternallyConsistentOfferWithoutHardCodedAmounts() {
        val changed=f.html().replace("১,২০০","৩,০০০").replace("৩০০","৫৫০").replace("৯০০","২,৪৫০").replace("৭৫","৮২")
        val v=read(f.doc(changed))
        assertNotNull("The source's new coherent fee must not be replaced by an old quote",v)
        assertEquals("৳৫৫০",v!!.bundlePrice);assertEquals("৮২",v.percent)
        assertFalse(v.agrees(f.listing));assertTrue(v.agrees(f.listing.copy(price="৳৫৫০",original="৳৩,০০০")))
    }

    @Test fun selectedCatalogKindUrlTitleAndBothFeesMustAgree() {
        val v=checkNotNull(read())
        for(wrong in listOf(f.listing.copy(bundle=false),f.listing.copy(url=Site.CATALOG+"/test-study-pack"),
            f.listing.copy(title="Different pack"),f.listing.copy(price="৳৩০১"),f.listing.copy(original=""))) assertFalse(v.agrees(wrong))
        assertFalse(v.agrees(null))
    }

    @Test fun rejectsOrdinaryOrWrongDocumentAndMissingDuplicateOrMismatchedIdentity() {
        val ordinary=Site.CATALOG+"/test-study-pack"
        assertNull(read(f.doc(f.html().replace("/bundles/","/courses/"),ordinary),ordinary))
        assertNull(read(f.doc(location=f.url+"-other")));assertNull(read(f.doc(),title="Another pack"))
        omitted("missing canonical"){it.select("link[rel=canonical]").remove()}
        omitted("second canonical"){it.head().append("<link rel='alternate CANONICAL' href='/bundles/test-study-pack'>")}
        omitted("wrong canonical"){it.selectFirst("link")!!.attr("href","/bundles/wrong")}
        omitted("second main"){it.body().append("<main></main>")}
        omitted("second header title"){it.selectFirst("header")!!.append("<h1 class=course-head__title>Other</h1>")}
        omitted("source title replaced"){it.selectFirst("h1")!!.text("Other pack")}
    }

    @Test fun noFallbackFromStandaloneCardItemListOrTextAndWithdrawnRefresh() {
        assertNull(read(f.doc(f.html(sum=""))));assertNull(read(f.doc(f.html(aside=""))))
        omitted("section withdrawn"){it.select(".bundle-sum").remove()}
        omitted("wrong section"){it.selectFirst("section")!!.attr("aria-labelledby","about-heading")}
        omitted("wrong heading"){it.selectFirst("#includes-heading")!!.attr("id","other")}
        omitted("nested in an included item"){val p=it.selectFirst(".bundle-sum")!!;p.wrap("<article></article>")}
        omitted("same sums in prose only"){it.select(".bundle-sum").remove();it.selectFirst(".course-main")!!.appendText("হিসাবটা দেখুন আলাদা আলাদা কিনলে ৳১,২০০ বান্ডেলে নিলে ৳৩০০ আপনার সাশ্রয় ৳৯০০ ৭৫% কম")}
    }

    @Test fun rejectsDuplicatePanelRowsPercentageAndSideCard() {
        omitted("duplicate panel"){it.selectFirst(".bundle-sum")!!.after(f.panel)}
        omitted("duplicate row"){it.selectFirst("dl")!!.append("<div><dt>আলাদা আলাদা কিনলে</dt><dd><del>৳১,২০০</del></dd></div>")}
        omitted("duplicate badge"){it.selectFirst(".bundle-sum__saved")!!.append("<span class=bundle-sum__percent>৭৫% কম</span>")}
        omitted("duplicate card"){it.selectFirst("aside")!!.after(f.card)}
        omitted("duplicate amount"){it.selectFirst(".price-card__price")!!.append("<span class=price-card__final>৳৩০০</span>")}
    }

    @Test fun rejectsRenamedLabelsMalformedNumbersAndConflictingArithmetic() {
        for((a,b) in listOf("হিসাবটা দেখুন" to "অনুমান","আলাদা আলাদা কিনলে" to "পুরোনো মূল্য",
            "বান্ডেলে নিলে" to "কোর্সের ফি","আপনার সাশ্রয়" to "কুপন","৭৫% কম" to "৭৪% কম",
            "৳৩০০" to "৳০৩০০","১,২০০" to "১২,০০","৯০০" to "৯৫০","৭৫% কম" to "৭৫%","৳৩০০" to "৳-৩০০",
            "১,২০০" to "৯৯৯৯৯৯৯৯৯৯৯৯৯৯৯৯৯৯৯")) {
            assertNull("bad field $a → $b",read(f.doc(f.html().replace(a,b))))
        }
        assertNull("arithmetically wrong even though card repeats it",read(f.doc(f.html().replace("৭৫","৬৬"))))
    }

    @Test fun refusesInconsistentPriceCardRegardlessOfOtherPlausibleMetadata() {
        for(bad in listOf(f.card.replace("৳৩০০","৳৩০১"),f.card.replace("১,২০০","১,২৫০"),
            f.card.replace("৯০০","৯০১"),f.card.replace("৭৫%","৭৬%"),f.card.replace("বান্ডেলের মূল্য","কোর্সের মূল্য"))) {
            assertNull(read(f.doc(f.html(aside=bad))))
        }
    }

    @Test fun hiddenInteractiveNestedAndNonPlainFieldsDoNotBecomeQuotes() {
        for((target,attr) in listOf("section" to "hidden",".bundle-sum__now" to "inert",
            ".bundle-sum__percent" to "aria-hidden","del" to "aria-disabled",".price-card__price" to "hidden")) {
            omitted("not visible $target $attr"){it.selectFirst(target)!!.attr(attr,"true")}
        }
        omitted("CSS-hidden"){it.selectFirst(".bundle-sum__saved")!!.attr("style","display:none")}
        omitted("closed details"){it.selectFirst(".bundle-sum")!!.wrap("<details></details>")}
        omitted("button in fee"){it.selectFirst(".bundle-sum__now dd")!!.html("<button>৳৩০০</button>")}
        omitted("interactive panel"){it.selectFirst(".bundle-sum")!!.attr("role","button")}
        omitted("hidden text appended"){it.selectFirst(".bundle-sum__saved")!!.append("<span hidden>৳৮০০</span>")}
    }
}
