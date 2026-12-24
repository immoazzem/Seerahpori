package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/** Invented product labels/prices and inert form values only; never an account snapshot. */
internal object SignedInGiftFixture {
    const val url=Site.ROOT+"/dashboard/gift"
    const val step="১. কী উপহার দেবেন? একটি বেছে নিন"
    fun item(name:String,price:String,was:String?)="""<button type="button" role="radio" aria-checked="false" class="gift-quick__item">
        <span class="gift-quick__img gift-quick__img--course"></span><span class="gift-quick__info">
        <small>কোর্স</small><strong>$name</strong><span>$price${was?.let{"<del>$it</del>"}.orEmpty()}</span></span>
        <span class="gift-quick__check"></span></button>"""
    fun doc(name:String="Fixture course A"):Document=Jsoup.parse("""<main class="dash"><header class="my-courses__head"><div>
        <h1 class="my-courses__title">উপহার</h1><p class="my-courses__subtitle">প্রিয়জনকে কোর্স, বান্ডেল, ওয়ার্কশপ বা বই উপহার দিন।</p>
        </div></header><section class="gift-dash"><form class="gift-quick" action="/ignored-fixture">
        <input type="hidden" name="senderName" value="synthetic-value-not-for-display">
        <input type="hidden" name="offer" value="synthetic-action-token">
        <p class="gift-quick__step">$step</p><div class="gift-quick__list" role="radiogroup" aria-label="$step">
        ${item(name,"৳৪২০","৳৬৭০")}${item("Fixture course B","৳৫১০",null)}
        </div></form></section></main>""",url)
}
