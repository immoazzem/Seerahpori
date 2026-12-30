package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/** Invented title and fees, retaining only the public schema. No enrollment or checkout. */
internal object BundleComparisonFixture {
    const val url="https://www.seerahpori.com/bundles/test-study-pack"
    const val title="Study pack QA"
    val listing=PublicCourse(url,title,"","৳৩০০","৳১,২০০","",true,"")
    const val panel="""<div class="bundle-sum"><p class="bundle-sum__title">হিসাবটা দেখুন</p>
        <dl class="bundle-sum__rows"><div><dt>আলাদা আলাদা কিনলে</dt><dd><del>৳<!-- -->১,২০০</del></dd></div>
        <div class="bundle-sum__now"><dt>বান্ডেলে নিলে</dt><dd>৳৩০০</dd></div></dl>
        <p class="bundle-sum__saved">আপনার সাশ্রয়<!-- --> ৳<!-- -->৯০০<span class="bundle-sum__percent">৭৫% কম</span></p></div>"""
    const val card="""<aside class="course-aside"><div class="price-card"><p class="price-card__label">বান্ডেলের মূল্য</p>
        <p class="price-card__price"><span class="price-card__final">৳৩০০</span><del class="price-card__original">৳১,২০০</del></p>
        <p class="price-card__save">আপনি বাঁচাচ্ছেন<!-- --> ৳<!-- -->৯০০<!-- --> (৭৫% ছাড়)</p></div></aside>"""
    fun html(sum:String=panel,aside:String=card)="""<head><link rel="canonical" href="/bundles/test-study-pack"></head>
        <main><div class="container course-layout"><div class="course-main">
        <header class="course-head"><h1 class="course-head__title">$title</h1></header>
        <section class="course-block" aria-labelledby="includes-heading"><h2 id="includes-heading" class="course-block__title">এই বান্ডেলে যা যা আছে</h2>
        <p class="course-block__text">Unrelated publisher prose: ৳৯,০০০</p>$sum</section></div>$aside</div></main>"""
    fun doc(markup:String=html(),location:String=url):Document=Jsoup.parse(markup,location)
}
