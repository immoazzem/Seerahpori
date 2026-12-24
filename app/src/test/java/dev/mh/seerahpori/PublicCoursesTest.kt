package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicCoursesTest {
    private fun course(id:String,title:String,category:String="",price:String="৳৫০০") =
        """<article class="course-card"><div class="course-card__body">
          <a class="course-card__category" href="/courses?category=cat-1">$category</a>
          <h2 class="course-card__title"><a href="$id">$title</a></h2>
          <span class="course-card__badge">অফার</span><p class="course-card__price">
          <span class="course-card__final">$price</span><del class="course-card__original">৳১,৫০০</del></p>
          </div></article>"""
    private fun bundle(id:String,title:String) =
        """<article class="course-card bundle-card"><a class="course-card__link" href="$id">
          <h3 class="course-card__title">$title</h3><p class="bundle-card__count">১টি কোর্স + ১৪টি ই-বুক</p>
          <span class="course-card__final">৳৫০০</span><del class="course-card__original">৳৪,৫০০</del>
          <span class="bundle-card__save">৳৪,০০০ সাশ্রয়</span></a></article>"""
    private fun doc(vararg cards:String)=Jsoup.parse("<main><section class='courses container'>"+cards.joinToString("")+"</section></main>")
    @Test fun strictCourseAndBundleLinks() {
        assertEquals(Site.CATALOG+"/test-course",PublicCourseRoutes.detail("/courses/test-course"))
        assertEquals(Site.ROOT+"/bundles/test-bundle",PublicCourseRoutes.detail("https://seerahpori.com/bundles/test-bundle"))
        listOf("/courses", "/courses/checkout", "/courses/test/preview", "/courses/test?start=1", "/courses/test#start",
            "//evil.test/courses/test", "https://evil.test/courses/test", "http://www.seerahpori.com/courses/test",
            "https://u@www.seerahpori.com/courses/test", "https://www.seerahpori.com:443/courses/test",
            "/courses/%2e%2e", "/courses/a%2fb", "/bundles/payment", "/dashboard/courses/test", "/courses/test\u0009"
        ).forEach { assertNull(it,PublicCourseRoutes.detail(it)) }
    }
    @Test fun parserSeparatesBundleAndCourseAndCopiesObservedMetadata() {
        val data=PublicCourses.list(doc(bundle("/bundles/pack","Bundle 14"),course("/courses/quran","Quran","কুরআন"),course("/courses/seerah","Seerah")))
        assertEquals(3,data.size)
        val pack=data[0]; assertTrue(pack.bundle); assertEquals("১টি কোর্স + ১৪টি ই-বুক",pack.bundleCount)
        assertEquals("৳৪,৫০০",pack.original); assertEquals("৳৪,০০০ সাশ্রয়",pack.offer)
        assertFalse(data[1].bundle); assertEquals("কুরআন",data[1].category); assertEquals("৳৫০০",data[1].price)
        assertEquals("৳১,৫০০",data[1].original); assertEquals("অফার",data[1].offer); assertEquals("",data[2].category)
    }
    @Test fun parserRejectsWrongKindAndExternalLinksAndDeduplicates() {
        val data=PublicCourses.list(doc(course("/bundles/wrong","Wrong"),bundle("/courses/wrong","Wrong"),
            course("https://outside.invalid/courses/bad","Bad"),course("/courses/good","Good"),course("/courses/good","Duplicate")))
        assertEquals(listOf("Good"),data.map { it.title })
    }
    @Test fun unexpectedPageIsErrorRatherThanInventedEmptyCatalog() {
        assertThrows(IllegalStateException::class.java) { PublicCourses.list(Jsoup.parse("<main><article class='course-card'>Login</article></main>")) }
        assertThrows(IllegalStateException::class.java) { PublicCourses.list(doc(course("/courses/checkout","Invalid"))) }
    }
    @Test fun localSearchFiltersTitleCategoryAndBundleWithoutChangingPrices() {
        val data=PublicCourses.list(doc(bundle("/bundles/pack","Bundle ১৪"),course("/courses/quran","Quran","কুরআন"),course("/courses/seerah","Seerah")))
        assertEquals(listOf("Bundle ১৪"),PublicCourses.search(data,"bundle 14").map { it.title })
        assertEquals(listOf("Quran"),PublicCourses.search(data,"কুরআন").map { it.title })
        assertEquals(listOf("Quran"),PublicCourses.search(data,"",category="কুরআন").map { it.title })
        assertEquals("৳৫০০",PublicCourses.search(data,"QURAN").single().price)
        assertEquals(3,PublicCourses.search(data,"").size)
    }
    @Test fun missingPriceStaysUnknownRatherThanFree() {
        val item=PublicCourses.list(doc(course("/courses/unknown","Unknown",price=""))).single()
        assertEquals("",item.price)
    }
}
