package dev.mh.seerahpori

import org.junit.Assert.*
import org.junit.Test

class PolicyVisitsTest {
    private val privacy=PolicyTab(Site.POLICY,"Privacy")
    private val terms=PolicyTab(Site.TERMS,"Terms")
    private val refund=PolicyTab(Site.REFUND,"Refund")
    private val root=PolicyVisit(privacy.copy(label=""))

    @Test fun repeatedDocumentHasDistinctVisitPositions() {
        val first=PolicyNavigation.enter(listOf(root),terms,6,17)
        val second=PolicyNavigation.enter(first,privacy,3,5)
        assertEquals(listOf(root.copy(item=6,offset=17),PolicyVisit(terms,3,5),PolicyVisit(privacy)),second)
        assertEquals("A new visit must not reset its ancestor's position",6,second.dropLast(2).last().item)
    }

    @Test fun oldCyclesCannotInflateSavedStateOrInventLinks() {
        val links=mapOf(privacy.url to terms,terms.url to refund,refund.url to privacy)
        var stack=listOf(root)
        repeat(160) { step ->
            val next=links.getValue(stack.last().tab.url)
            val previous=stack.last().tab.url
            stack=PolicyNavigation.enter(stack,next,step,11)
            assertTrue(stack.size<=64)
            assertEquals(root.tab,stack.first().tab)
            assertEquals(next,stack.last().tab)
            assertEquals(previous,stack[stack.lastIndex-1].tab.url)
            assertEquals(step,stack[stack.lastIndex-1].item)
            for((a,b) in stack.zipWithNext()) assertEquals(links[a.tab.url],b.tab)
        }
    }

    @Test fun oneNavigationReadsEachDistinctDocumentOnceButRefreshRevalidatesEachEdge() {
        val tabs=listOf(privacy,terms,refund)
        val visits=listOf(root,PolicyVisit(terms),PolicyVisit(privacy),PolicyVisit(refund))
        var removed=false
        val requests=mutableListOf<String>()
        fun read(url:String):PublicPolicy {
            requests.add(url)
            val current=tabs.single { it.url==url }
            val available=if(removed && url==privacy.url) tabs-terms else tabs
            return PublicPolicy(url,current.label,"Read","Revision",emptyList(),PolicyHeader(available))
        }
        assertEquals(refund.url,PolicyNavigation.read(visits,::read).document?.url)
        assertEquals(listOf(privacy.url,terms.url,refund.url),requests)
        requests.clear();removed=true
        assertNull(PolicyNavigation.read(visits,::read).document)
        assertEquals(listOf(privacy.url),requests)
    }
}
