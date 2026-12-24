package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicCourseCategoriesTest {
    private val a="/courses?category=category-a1b2c3"
    private val b="/courses?category=category-00abcd"
    private fun ctl(url:String,title:String,n:String,current:Boolean=false)=
        """<a class="course-filter${if(current) " is-active" else ""}" ${if(current) "aria-current='page'" else ""} href="$url">$title<span class="course-filter__count">$n</span></a>"""
    private fun doc(controls:String,cards:String="")=Jsoup.parse("<main><section class='courses'><nav class='course-filters'>$controls</nav>$cards</section></main>")
    private fun card(slug:String)= """<article class="course-card"><h2 class="course-card__title"><a href="/courses/$slug">$slug</a></h2></article>"""
    private fun bundle()="""<article class="course-card bundle-card"><a class="course-card__link" href="/bundles/sample"><h3 class="course-card__title">Bundle</h3></a></article>"""
    private fun fail(controls:String,cards:String="",expected:String=Site.ROOT+a) {
        assertThrows(IllegalStateException::class.java) { PublicCourseCategories.parse(expected,doc(controls,cards)) }
    }
    @Test fun onlyExactFirstPartyAdvertisedCategoryRouteShapesAreAdmitted() {
        assertEquals(Site.CATALOG,PublicCourseCategories.route("/courses"))
        assertEquals(Site.ROOT+a,PublicCourseCategories.route(a))
        assertEquals(Site.ROOT+a,PublicCourseCategories.route(Site.ROOT+a))
        listOf(a+"&coupon=X",a+"#anchor",a+"%20",a+"/extra","?category=category-a1b2c3",
            "https://x.invalid"+a,"https://www.seerahpori.com:443"+a,"//www.seerahpori.com"+a,
            "https://u@www.seerahpori.com"+a, "/courses?category=../account","/courses?user=a1b2c3",
            "/dashboard/courses","/courses?category=category-ABCD12","/courses?category=category-aa0000&category=category-bb0000"
        ).forEach { assertNull(it,PublicCourseCategories.route(it)) }
    }
    @Test fun allCourseCountExcludesBundleButKeepsItVisible() {
        val all=ctl("/courses","All","১",true)+ctl(a,"History","১")
        val page=PublicCourseCategories.parse(Site.CATALOG,doc(all,bundle()+card("listed")))
        assertEquals(listOf("All","History"),page.filters.map { it.title })
        assertEquals(listOf(1,1),page.filters.map { it.count })
        assertEquals(listOf("Bundle","listed"),page.items.map { it.title })
    }
    @Test fun categoryUsesItsOwnResultsEvenWhenCourseBadgeIsAbsent() {
        val nav=ctl("/courses","All","8")+ctl(a,"History","১",true)+ctl(b,"Other","০")
        val page=PublicCourseCategories.parse(Site.ROOT+a,doc(nav,card("only-on-category-page")))
        assertEquals("only-on-category-page",page.items.single().title)
        assertEquals("",page.items.single().category)
        assertEquals(0,page.filters.last().count)
    }
    @Test fun blankOnlyMeansEmptyIfOfficialActiveCountIsZeroAndNoCardIsUnreadable() {
        val nav=ctl("/courses","All","২")+ctl(a,"History","০",true)
        assertTrue(PublicCourseCategories.parse(Site.ROOT+a,doc(nav)).items.isEmpty())
        fail(nav,"<article class='course-card'>Unrecognized</article>")
        fail(ctl("/courses","All","২")+ctl(a,"History","১",true))
        fail(ctl("/courses","All","২")+ctl(a,"History","unknown",true))
    }
    @Test fun wrongOrAmbiguousRoutesNeverReplaceRequestedCategoryWithAll() {
        fail(ctl("/courses","All","0",true)+ctl(a,"History","০"))
        fail(ctl("/courses","All","0",true)+ctl(a,"History","০",true))
        fail(ctl("/courses","All","0")+ctl(a,"History","০",true)+ctl(a,"Same link","0"))
        fail(ctl("/courses","All","1")+ctl(a,"History","১",true)+ctl("https://outside.invalid","Other","1"),card("listed"))
        fail(ctl("/courses","All","1")+ctl(a,"History","1",true).replace("aria-current='page'",""))
    }
}
