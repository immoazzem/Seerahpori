package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicReference
import org.jsoup.Jsoup
import org.junit.Assert.*

/** Anonymous synthetic documents, not archived publisher content. Only the external document changes. */
internal fun ComposeContentTestRule.checkPolicyWithdrawal() {
    val names=mapOf("privacy" to "Privacy", "terms" to "Terms", "refund" to "Refund")
    val mode=AtomicReference("listed")
    val reads=CopyOnWriteArrayList<String>()
    val external=CopyOnWriteArrayList<String>()
    val restore=StateRestorationTester(this)
    fun load(url:String):PublicPolicy {
        val slug=url.substringAfterLast('/')
        require(url==Site.ROOT+"/"+slug && slug in names)
        val current=mode.get()
        reads.add(slug)
        val tabs=names.entries.joinToString("") { (key,name) ->
            if(slug=="privacy" && key=="terms" && current=="withdrawn") ""
            else {
                val attrs=if(key==slug) """class="legal__tab is-active" aria-current="page"""" else """class="legal__tab""""
                val href=when {
                    slug!="privacy" || key!="terms" -> "/"+key
                    current=="bad-target" -> "/terms?next=private"
                    current=="foreign" -> "https://elsewhere.invalid/terms"
                    else -> "/"+key
                }
                val extraAttr=when {
                    slug=="privacy" && key=="terms" && current=="hidden-tab" -> "hidden"
                    slug=="privacy" && key=="terms" && current=="disabled-tab" -> """aria-disabled="true""""
                    slug=="privacy" && key=="terms" && current=="second-current" -> """aria-current="page""""
                    else -> ""
                }
                val label=when {
                    slug=="privacy" && key=="terms" && current=="swapped-label" -> "Not the terms"
                    key=="terms" && current=="rename-both" -> "Renamed document"
                    else -> name
                }
                """<a $attrs $extraAttr href="$href">$label</a>"""
            }
        }
        val canonical=if(slug=="terms" && current=="wrong-canonical") "/refund" else "/"+slug
        val heading=when { slug=="terms" && current=="wrong-title" -> "Unexpected document"; slug=="terms" && current=="rename-both" -> "Renamed document"; else -> names.getValue(slug) }
        val extra=if(slug=="privacy" && current=="duplicate") """<a class="legal__tab" href="/terms">Other terms</a>""" else ""
        val extraHead=when {
            slug=="privacy" && current=="base" -> """<base href="https://elsewhere.invalid/">"""
            slug=="privacy" && current=="double-canonical" -> """<link rel="canonical" href="/terms">"""
            else -> ""
        }
        val hidden=if(slug=="privacy" && current=="hidden-nav") """aria-hidden="true"""" else ""
        val header=if(current=="footer-only") "" else """<nav class="legal__tabs" aria-label="নীতিমালা" $hidden>$tabs$extra</nav>"""
        val doc=Jsoup.parse("""<html><head>$extraHead<link rel="canonical" href="$canonical"></head><body><main class="legal">
            <div class="container legal__wrap">$header<article class="legal__doc"><h1 class="legal__title">$heading</h1>
            <p class="legal__lead">Lead for $slug</p><p class="legal__updated">Revision</p>
            <section class="legal__section"><h2>Read</h2><p>Document paragraph</p></section>
            <section class="legal__contact"><h2>Contact</h2><p>Information</p></section></article></div></main>
            <footer><nav class="legal__tabs">$tabs<a class="legal__tab" href="/terms">Footer terms</a></nav></footer></body></html>""",url)
        return PublicServices.policy(url,doc)
    }
    restore.setContent { StudyTheme(true) {
        PublicServicesPage(Site.POLICY,{}, {external.add(it)},loadPolicy=::load)
    } }
    fun seen(tag:String)=onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    fun await(tag:String)=waitUntil(18000) { seen(tag) }
    fun tab(name:String)=onNodeWithTag("policy-tab-"+name)
    fun refresh()=onNodeWithContentDescription("Refresh").performClick()
    fun listed(name:String)=waitUntil(18000) { onAllNodesWithText("Lead for "+name).fetchSemanticsNodes().isNotEmpty() }
    await("public-policy")
    tab("terms").assertHasClickAction().performClick()
    await("public-policy"); listed("terms")
    val beforeChild=setOf("withdrawn","bad-target","duplicate","footer-only","hidden-tab","disabled-tab",
        "hidden-nav","foreign","base","double-canonical","second-current","swapped-label","rename-both")
    for(issue in beforeChild+listOf("wrong-canonical","wrong-title")) {
        val before=reads.count { it=="terms" }
        val sourceBefore=reads.count { it=="privacy" }
        mode.set(issue)
        if(issue=="withdrawn") restore.emulateSavedInstanceStateRestore() else refresh()
        await("policy-link-unavailable")
        onNodeWithTag("public-policy").assertDoesNotExist()
        onNodeWithTag("public-services-official").assertDoesNotExist()
        onNodeWithText("Unexpected document").assertDoesNotExist()
        runOnIdle {
            assertEquals("Every unavailable decision must use one fresh root response",sourceBefore+1,reads.count { it=="privacy" })
            assertEquals("Check the source before a child GET; read a listed target once to check its identity",
                if(issue in beforeChild) before else before+1,reads.count { it=="terms" })
        }
        mode.set("listed");refresh();await("public-policy");listed("terms")
    }
    // An open grandchild must not survive loss of the first link in its path.
    tab("refund").performClick();await("public-policy");listed("refund")
    val beforeRefund=reads.count { it=="refund" }
    mode.set("withdrawn");refresh();await("policy-link-unavailable")
    runOnIdle { assertEquals(beforeRefund,reads.count { it=="refund" }) }
    val rootReads=reads.count { it=="privacy" }
    onNodeWithContentDescription("Back").performClick()
    // First synchronize the UI after Back, even when the new read has not started yet.
    waitUntil(18000) { seen("policy-link-unavailable") && reads.count { it=="privacy" }>rootReads }
    onNodeWithContentDescription("Back").performClick();await("public-policy");listed("privacy")
    tab("terms").assertDoesNotExist()
    tab("refund").assertHasClickAction()
    runOnIdle { assertTrue(external.isEmpty()) }
}
