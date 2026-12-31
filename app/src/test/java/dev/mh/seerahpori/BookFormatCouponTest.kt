package dev.mh.seerahpori

import org.junit.Assert.*
import org.junit.Test

class BookFormatCouponTest {
    companion object {
        const val notice="The bookstore shows a coupon-code option for this edition."
        const val toggle="""<button type="button" class="coupon__toggle coupon--compact"><svg aria-hidden="true"></svg>কুপন কোড আছে?</button>"""
        fun group(label:String,control:String)=PublicBookTermsFixture.offer(label,"৳১০","",control)
        fun box(button:String)= """<div class="enroll__coupon">$button</div>"""
        fun parsed(vararg groups:String)=PublicBooks.detail(PublicBookMetadataFixture.url,
            PublicBookTermsFixture.detail(groups.joinToString(""),""))
    }
    @Test fun editionsDoNotBorrowAdjacentCouponOptions() {
        val b=parsed(group("Print",""),group("Digital",box(toggle)))
        assertEquals(listOf("Print" to false,"Digital" to true),b.prices.map { it.label to it.couponPrompt })
    }
    @Test fun hiddenDisabledAmbiguousAndUnknownPromptsAreNotAdvertised() {
        listOf(toggle.replace("<button","<button hidden"),toggle.replace("<button","<button disabled"),
            toggle.replace("<button","<button inert"),toggle.replace("<button","<button aria-disabled=true"),
            toggle.replace("button\" class","submit\" class"),toggle+toggle,toggle.replace("কুপন কোড আছে?","Learn more"),
            toggle.replace("কুপন কোড আছে?","<span hidden>কুপন কোড আছে?</span>")).forEach { broken ->
            assertFalse(parsed(group("Digital",box(broken))).prices.single().couponPrompt)
        }
        assertFalse(parsed(group("Print",box(toggle).replace("class=","hidden class="))).prices.single().couponPrompt)
    }
    @Test fun couponActionsOrInputsElsewhereAreNotOffers() {
        val group=group("Digital","<input name='coupon' />")
        val d=PublicBookTermsFixture.detail(group,box(toggle))
        assertFalse(PublicBooks.detail(PublicBookMetadataFixture.url,d).prices.single().couponPrompt)
    }
}
