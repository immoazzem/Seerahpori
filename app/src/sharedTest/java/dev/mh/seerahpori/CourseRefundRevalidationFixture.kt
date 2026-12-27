package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicReference
import org.jsoup.Jsoup
import org.junit.Assert.*

/** Synthetic anonymous publications; no identities, orders or production endpoints are available. */
internal fun ComposeContentTestRule.checkCourseRefundRevalidation() {
    val ui=this
    val src=Site.CATALOG+"/policy-example"
    val names=mapOf(Site.REFUND to "রিফান্ড পলিসি", Site.TERMS to "Terms")
    val mode=AtomicReference("valid")
    val calls=CopyOnWriteArrayList<String>()
    val external=CopyOnWriteArrayList<String>()
    val restore=StateRestorationTester(ui)
    fun loadPolicy(url:String):PublicPolicy {
        calls.add(url)
        val label=names.getValue(url)
        val bad=if(url==Site.REFUND) mode.get() else "valid"
        val title=if(bad=="wrong-title") "Other document" else label
        val attrs="""class="legal__tab is-active" aria-current="page""""
        val tabs=names.entries.joinToString("") { (u,name) ->
            val a=if(u==url) attrs else """class="legal__tab""""
            """<a $a href="${u.removePrefix(Site.ROOT)}">$name</a>"""
        }
        val head=when(bad) {
            "wrong-canonical" -> """<link rel="canonical" href="/terms">"""
            "no-canonical" -> ""
            else -> """<link rel="canonical" href="${url.removePrefix(Site.ROOT)}">"""
        }
        val nav=if(bad=="no-current") "" else """<nav aria-label="নীতিমালা" class="legal__tabs">$tabs</nav>"""
        val doc=Jsoup.parse("""<head>$head</head><body><main class="legal"><div class="legal__wrap">$nav
            <article class="legal__doc"><h1 class="legal__title">$title</h1><p class="legal__lead">Body $label</p>
            <p class="legal__updated">Revision</p><section class="legal__section"><h2>Rules</h2><p>Rule one</p></section>
            <section class="legal__contact"><h2>Contact</h2><p>Information</p></section></article></div></main></body>""",url)
        return PublicServices.policy(url,doc)
    }
    restore.setContent { StudyTheme(true) {
        PublicCourseCatalog({}, { external.add(it) }, load={ u ->
            check(u==Site.CATALOG);calls.add(u)
            PublicCourseIndex(if(mode.get()=="unlisted") emptyList() else listOf(
                PublicCourse(src,"Policy example","","","","",false,"")), emptyList())
        },loadDetail={ u ->
            check(u==src);calls.add(u)
            val link=if(mode.get()=="withdrawn") "" else """<a href="/refund">রিফান্ড পলিসি</a>"""
            PublicCourseDetails.parse(u,Jsoup.parse("""<head><link rel="canonical" href="$u"></head><body>
            <main><h1 class="course-head__title">Policy example</h1><aside class="course-aside"><div class="price-card">
            <span class="price-card__final">৳১০</span></div></aside></main>
            <footer><div><h4>নীতিমালা</h4>$link</div></footer></body>""",u))
        },loadPolicy=::loadPolicy)
    } }
    fun visible(tag:String)=ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    fun await(tag:String)=ui.waitUntil(25000){ visible(tag) }
    fun next(issue:String,tag:String,reset:Boolean=false):List<String> {
        val n=calls.size; mode.set(issue)
        if(reset) restore.emulateSavedInstanceStateRestore() else ui.onNodeWithContentDescription("Refresh").performClick()
        ui.waitUntil(25000){visible(tag) && calls.size>n}
        ui.waitForIdle()
        return calls.drop(n)
    }
    await("public-course-search")
    ui.onNodeWithTag("public-course-search").performTextInput("Policy")
    ui.onNodeWithText("View details").performClick();await("public-course-detail")
    ui.onNodeWithTag("public-course-detail").performScrollToNode(hasTestTag("course-refund-policy"))
    ui.onNodeWithTag("course-refund-policy").performClick();await("public-policy")
    ui.onNodeWithTag("policy-tab-refund").assertIsSelected()
    ui.onNodeWithTag("public-services-official").assertDoesNotExist()
    ui.onNodeWithText("Body "+names.getValue(Site.REFUND)).assertIsDisplayed()
    for(issue in listOf("wrong-canonical","wrong-title","no-canonical","no-current")) {
        val reads=next(issue,"policy-link-unavailable")
        assertEquals(listOf(Site.CATALOG,src,Site.REFUND),reads)
        ui.onNodeWithTag("public-services-official").assertDoesNotExist()
        ui.onNodeWithTag("public-policy").assertDoesNotExist()
        next("valid","public-policy")
    }
    ui.onNodeWithTag("policy-tab-terms").performClick();await("public-policy")
    ui.waitUntil(18000){ui.onAllNodes(hasTestTag("policy-tab-terms") and isSelected()).fetchSemanticsNodes().isNotEmpty()}
    ui.onNodeWithText("Body Terms").assertIsDisplayed()
    // Recreating a linked grandchild after withdrawal must never fetch either policy.
    assertEquals(listOf(Site.CATALOG,src),next("withdrawn","policy-link-unavailable",reset=true))
    ui.onNodeWithTag("public-services-official").assertDoesNotExist()
    assertEquals(listOf(Site.CATALOG),next("unlisted","policy-link-unavailable"))
    assertEquals(listOf(Site.CATALOG,src,Site.REFUND,Site.TERMS),next("valid","public-policy"))
    ui.onNodeWithContentDescription("Back").performClick()
    ui.waitUntil(18000){ui.onAllNodes(hasTestTag("policy-tab-refund") and isSelected()).fetchSemanticsNodes().isNotEmpty()}
    ui.onNodeWithContentDescription("Back").performClick();await("public-course-detail")
    ui.onNodeWithTag("course-refund-policy").assertIsDisplayed()
    ui.onNodeWithContentDescription("Back").performClick();await("public-course-search")
    ui.onNodeWithTag("public-course-search").assertTextContains("Policy")
    ui.runOnIdle { assertTrue(external.isEmpty()) }
}
