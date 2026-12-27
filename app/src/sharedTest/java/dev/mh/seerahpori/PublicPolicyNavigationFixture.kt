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
                val href=if(slug=="privacy" && key=="terms" && current=="bad-target") "/terms?next=private" else "/"+key
                val label=if(slug=="privacy" && key=="terms" && current=="swapped-label") "Not the terms" else name
                """<a $attrs href="$href">$label</a>"""
            }
        }
        val canonical=if(slug=="terms" && current=="wrong-canonical") "/refund" else "/"+slug
        val heading=if(slug=="terms" && current=="wrong-title") "Unexpected document" else names.getValue(slug)
        val extra=if(slug=="privacy" && current=="duplicate") """<a class="legal__tab" href="/terms">Other terms</a>""" else ""
        val header=if(current=="footer-only") "" else """<nav class="legal__tabs" aria-label="নীতিমালা">$tabs$extra</nav>"""
        val doc=Jsoup.parse("""<html><head><link rel="canonical" href="$canonical"></head><body><main class="legal">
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
    fun listed(name:String)=onNodeWithText("Lead for "+name).assertExists()
    await("public-policy")
    tab("terms").assertHasClickAction().performClick()
    await("public-policy"); listed("terms")
    for(issue in listOf("withdrawn","bad-target","duplicate","wrong-canonical","wrong-title","swapped-label","footer-only")) {
        val before=reads.count { it=="terms" }
        mode.set(issue)
        if(issue=="withdrawn") restore.emulateSavedInstanceStateRestore() else refresh()
        await("policy-link-unavailable")
        onNodeWithTag("public-policy").assertDoesNotExist()
        onNodeWithTag("public-services-official").assertDoesNotExist()
        onNodeWithText("Unexpected document").assertDoesNotExist()
        if(issue in setOf("withdrawn","bad-target","duplicate","footer-only"))
            runOnIdle { assertEquals("No child GET for a withdrawn or ambiguous header link",before,reads.count { it=="terms" }) }
        mode.set("listed");refresh();await("public-policy");listed("terms")
    }
    // An open grandchild must not survive loss of the first link in its path.
    tab("refund").performClick();await("public-policy");listed("refund")
    val beforeRefund=reads.count { it=="refund" }
    mode.set("withdrawn");refresh();await("policy-link-unavailable")
    runOnIdle { assertEquals(beforeRefund,reads.count { it=="refund" }) }
    onNodeWithContentDescription("Back").performClick();await("policy-link-unavailable")
    onNodeWithContentDescription("Back").performClick();await("public-policy");listed("privacy")
    tab("terms").assertDoesNotExist()
    tab("refund").assertHasClickAction()
    runOnIdle { assertTrue(external.isEmpty()) }
}
