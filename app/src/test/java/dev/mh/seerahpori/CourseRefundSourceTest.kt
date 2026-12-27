package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class CourseRefundSourceTest {
    private val u=Site.CATALOG+"/public-policy-test"
    private val label="রিফান্ড পলিসি"
    private val link="""<a href="/refund">$label</a>"""
    private fun source(group:String=link,heading:String="নীতিমালা",head:String="",before:String="",after:String="",
        canonical:String=u,location:String=u,groupAttr:String="",source:String=u):PolicyTab? {
        val doc=Jsoup.parse("""<html><head><link rel="canonical" href="$canonical">$head</head><body><main>
            <h1 class="course-head__title">Example</h1></main><footer>$before<div $groupAttr><h4>$heading</h4>
            <ul><li>$group</li></ul></div>$after</footer></body></html>""",location)
        return CourseRefundSource.link(source,doc)
    }
    @Test fun onlyTheLabelledPolicyColumnRepresentsTheCourseLink() {
        val bottom="""<div><a href="/refund">$label</a></div>"""
        assertEquals(PolicyTab(Site.REFUND,label),source(after=bottom))
        assertNull(source(group="",after=bottom))
        assertNull(source(heading="Not policies"))
        assertNull(source(before="""<div><h4>নীতিমালা</h4>$link</div>"""))
        assertNull(source(group=link+link))
        assertNull(source(group="""<a href="/refund">A different destination label</a>"""))
    }
    @Test fun anIdentifiedOrdinarySourceAndPlainVisibleRefundTargetAreRequired() {
        for(h in listOf("/refund?code=x","/refund#contact","https://elsewhere.invalid/refund","/terms","/courses/public-policy-test/checkout"))
            assertNull(h,source(group="""<a href="$h">$label</a>"""))
        for(attr in listOf("hidden","inert","aria-disabled='true'","style='opacity:0'","class='sr-only'","onclick='noop()'","download","ping='/log'"))
            assertNull(attr,source(group="""<a href="/refund" $attr>$label</a>"""))
        assertNull(source(group="""<a href="/refund"><span>$label</span></a>"""))
        assertNull(source(groupAttr="aria-hidden='true'"))
        assertNull(source(head="""<base href="https://elsewhere.invalid/">"""))
        assertNull(source(head="""<link href="$u" rel="canonical">"""))
        assertNull(source(canonical=Site.CATALOG+"/other"))
        assertNull(source(location=Site.CATALOG+"/other"))
        assertNull(source(source=Site.ROOT+"/bundles/public-policy-test"))
    }
}
