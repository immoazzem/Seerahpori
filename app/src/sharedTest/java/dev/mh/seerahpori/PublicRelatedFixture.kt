package dev.mh.seerahpori

import org.jsoup.Jsoup

/** Completely synthetic catalog and recommendations; never bring a real user's shelf into QA. */
internal object PublicRelatedFixture {
    val source=PublicBookMetadataFixture.url
    val next=Site.BOOKS+"/second"
    const val nextTitle="Other guide"
    const val heading="More from this shelf"
    fun card(url:String,title:String,extra:String="")="""<li class="more-books__item"><a class="more-books__link" href="$url">
      <span class="more-books__name">$title</span>$extra</a></li>"""
    fun shelf(rows:String)="""<section class="more-books" aria-labelledby="more-books-heading"><div class="container">
      <div class="more-books__head"><h2 id="more-books-heading" class="more-books__title">$heading</h2></div>
      <ul class="more-books__shelf">$rows</ul></div></section>"""
    fun sourceDetail(rows:String=card(next,nextTitle,price)+card("/books/unlisted","Unlisted guide"))=
        PublicBookMetadataFixture.detail().apply {selectFirst("main")!!.append(shelf(rows))}
    const val price="""<span class="more-books__author">Second author</span><span class="more-books__price">৳৫০<del>৳১২০</del></span>
       <span class="more-books__stand"><span class="more-books__off">৫৮% ছাড়</span></span>"""
    fun moreDetail()=Jsoup.parse("""<head><link rel="canonical" href="$next"></head><main><div class="book-layout">
      <div class="book-top__grid"><div class="book-top__info"><h1 class="book-top__title">$nextTitle</h1>
      <p class="book-top__subtitle">Inside the second native detail</p></div></div></div></main>""")
}
