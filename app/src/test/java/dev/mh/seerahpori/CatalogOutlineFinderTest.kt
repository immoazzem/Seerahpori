package dev.mh.seerahpori

import org.junit.Assert.*
import org.junit.Test

class CatalogOutlineFinderTest {
    private val a=PublicLesson("Dates","ক্লাস ১.১",true,"known")
    private val b=PublicLesson("Later dates","ক্লাস ১.১০",false,null,true)
    private val c=PublicLesson("Practice","ক্লাস ২.১",true,null,true)
    private val modules=listOf(PublicModule("Intro","",listOf(a,b)),PublicModule("Review","",listOf(c)))
    @Test fun exactNumbersAcrossScriptsKeepOriginalIdentity() {
        assertEquals(listOf(a),findPublicOutline(modules," 1.1 ",false,false).single().second.lessons)
        assertEquals(listOf(1),findPublicOutline(modules,"২.১",false,false).map { it.first })
        assertEquals(modules,findPublicOutline(modules,"",false,false).map { it.second })
    }
    @Test fun namedModulesAndTitlesRespectBothFiltersAndNeverInventPlayableTargets() {
        assertEquals(listOf(a),findPublicOutline(modules,"DATES",true,false).single().second.lessons)
        assertEquals(listOf(b),findPublicOutline(modules,"Intro",false,true).single().second.lessons)
        assertEquals(listOf(c),findPublicOutline(modules,"",true,true).single().second.lessons)
        assertNull(findPublicOutline(modules,"review",true,true).single().second.lessons.single().preview)
        assertTrue(findPublicOutline(modules,"dates",true,true).isEmpty())
    }
    @Test fun replacingPublisherRowsWithdrawsRemovedMatches() {
        assertEquals(listOf(a),findPublicOutline(modules,"1.1",true,false).single().second.lessons)
        val revised=listOf(modules.first().copy(lessons=listOf(a.copy(free=false,preview=null),b)))
        assertTrue(findPublicOutline(revised,"1.1",true,false).isEmpty())
        assertNull(findPublicOutline(revised,"1.1",false,false).single().second.lessons.single().preview)
    }
}
