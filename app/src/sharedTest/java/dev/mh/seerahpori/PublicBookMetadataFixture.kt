package dev.mh.seerahpori

import org.jsoup.Jsoup

/** All text is invented for QA. No real book text, private links or identity. */
internal object PublicBookMetadataFixture {
    val url=Site.BOOKS+"/sample-catalog-title"
    const val subtitle="Listening practice ১২"
    const val title="Example study guide"
    const val about="Example summary for readers."
    fun shelf()=Jsoup.parse("""<main><article class=book-card><a class=book-card__link href="$url">
        <h2 class=book-card__title>$title</h2><p class=book-card__subtitle>$subtitle</p>
        <span class=book-card__author>Example author</span></a></article>
        <article class=book-card><a class=book-card__link href="/books/second"><h2 class=book-card__title>Other guide</h2></a></article></main>""")
    fun section(id:String,title:String,body:String)="""<section class="book-section" aria-labelledby="$id-heading"><h2 class=book-section__title id="$id-heading">$title</h2>$body</section>"""
    fun detail()=Jsoup.parse("""<head><link rel=canonical href="$url"></head><main><div class=book-layout>
        <div class=book-top__grid><div class=book-top__info><h1 class=book-top__title>$title</h1><p class=book-top__subtitle>$subtitle</p></div></div>
        <aside class=book-layout__side><div class=book-price-card><p class=price-card__final>৳১০০</p></div>
        ${section("about","Outside section","<p class=book-section__text>Account prompt</p>")}</aside>
        <div class=book-layout__body>
        ${section("about","About the book","<p class=book-section__text>$about <button>Buy</button><span hidden>Not visible</span></p>")}
        ${section("highlights","What's inside","<ul class=book-highlights><li><svg><title>Icon</title></svg>First topic</li><li>Second topic</li></ul>")}
        ${section("contents","Contents","<ol class=book-toc><li><span class=book-toc__num>০১</span><span class=book-toc__name>Original heading</span></li></ol>")}
        ${section("author","About the author","<div class=book-author><div class=book-author__text><p class=book-author__name>Example author</p><p class=book-section__text>Example public biography.</p></div></div>")}
        ${section("specs","Book details","<dl class=book-specs><div><dt>Edition</dt><dd>Second edition</dd></div><div><dt>Orphan</dt></div><div><dd>Unpaired</dd></div></dl>")}
        ${section("other","Not public book information","<p class=book-section__text>Unrelated details</p>")}
        </div></div></main>""")
}
