package dev.mh.seerahpori

import org.jsoup.Jsoup

/** Invented public book metadata only. No actual customer, order, purchased text or payment URL. */
internal object PublicBookTermsFixture {
    fun offer(label:String,price:String,offer:String,note:String)="""<div class=book-buy>
      <p class=price-card__label>$label</p>
      <div class=price-card__price><span class=price-card__final>$price</span></div>
      $offer<div class=enroll><a href="/checkout">Do not copy CTA</a>$note</div></div>"""
    val digital=offer("Digital edition","৳৬০","<p class=price-card__save>Save ৳৪০ (৪০%)</p>",
        "<p class=enroll__note>Available on the dashboard after payment.<button>Action only</button><span hidden>Hidden note</span></p>")
    val print=offer("Print edition","৳২২০","", "<p class=enroll__note>Delivery quoted separately.</p>")
    val free=offer("Free edition","ফ্রি","","")
    fun detail(body:String=digital+print+free,
               terms:String="""<ul class=book-trust><li><svg><title>Do not print icon</title></svg>Terms are provided by the bookstore.</li></ul>""")=
        Jsoup.parse("""<head><link rel=canonical href="${PublicBookMetadataFixture.url}"></head>
        <main><div class=book-layout><div class=book-top__grid><h1 class=book-top__title>${PublicBookMetadataFixture.title}</h1></div>
        <aside class=book-layout__side><div class="price-card book-price-card">$body$terms</div></aside></div></main>""")
}
