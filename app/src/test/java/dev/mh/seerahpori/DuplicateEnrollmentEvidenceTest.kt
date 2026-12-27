package dev.mh.seerahpori

import org.junit.Assert.*
import org.junit.Test

class DuplicateEnrollmentEvidenceTest {
    private val f=DuplicateEnrollmentFixture
    private fun courses(body:String, fallback:Boolean=false):List<Enrollment> {
        val routes=mutableListOf<String>()
        val library=Student.library { route ->
            routes.add(route)
            EnrollmentHomeFixture.doc(if(fallback && route==Student.MINE) "<main>Loading</main>" else body,route)
        }
        assertEquals(if(fallback) listOf(Student.MINE,Site.DASHBOARD) else listOf(Student.MINE),routes)
        assertEquals(LibraryState.Ready,library.status)
        return library.courses
    }
    @Test fun bothSourceOrdersKeepOneMembershipWithoutElectingAProgressRecord() {
        for(phase in 0..1) for(fallback in listOf(false,true)) {
            val items=courses(f.html(phase),fallback)
            assertEquals(listOf(f.conflict,f.identical,f.shared,f.marker(phase)),items.map { it.name })
            assertFalse("Conflicting counts appeared as "+items[0].done+"/"+items[0].total,items[0].hasKnownProgress)
            assertFalse("Shared destination does not settle two counts",items[2].hasKnownProgress)
            assertEquals(4 to 4,items[1].done to items[1].total)
            assertEquals(1 to 4,items[3].done to items[3].total)
        }
    }
    @Test fun continueRequiresAnAgreedDestinationIndependentOfCountAgreement() {
        for(phase in 0..1) {
            val items=courses(f.html(phase))
            assertTrue("Conflicting Continue chose "+items[0].resume,items[0].resume.isEmpty())
            assertTrue("Matching counts do not choose a lesson",items[3].resume.isEmpty())
            assertEquals(Site.ROOT+"/learn/duplicate-shared/common",items[2].resume)
            assertEquals(Site.ROOT+"/learn/duplicate-identical/same",items[1].resume)
        }
        val restored=courses(f.html(2)).first()
        assertEquals(3 to 8,restored.done to restored.total)
        assertEquals(Site.ROOT+"/learn/duplicate-mixed/lesson-c",restored.resume)
    }
    @Test fun incompleteVisibleCopyDoesNotCorroborateKnownProgressOrReplaceItOnReordering() {
        val known=f.card("Example partial","duplicate-partial","next","3")
        val partial=f.card("Example partial","duplicate-partial","next",null)
        for(html in listOf(known+partial,partial+known)) {
            val item=courses(html).single()
            assertFalse("An unknown copy is not confirmation",item.hasKnownProgress)
            assertEquals(Site.ROOT+"/learn/duplicate-partial/next",item.resume)
        }
    }
    @Test fun aHiddenTemplateCopyIsNotAnEnrollmentOrAnEqualVote() {
        val visible=f.card("Example visible","duplicate-hidden","current","3")
        val hidden=f.card("Old hidden name","duplicate-hidden","withdrawn","8",attributes="aria-hidden='true'")
        val ghost=f.card("Hidden-only course","duplicate-ghost","old","4",attributes="hidden")
        for(html in listOf(hidden+visible+ghost,visible+ghost+hidden)) {
            val item=courses(html).single()
            assertEquals("Example visible",item.name)
            assertEquals(3 to 8,item.done to item.total)
            assertEquals(Site.ROOT+"/learn/duplicate-hidden/current",item.resume)
        }
    }
    @Test fun discrepantSupportingTextIsNotReusedAsAConfirmedNextLessonOrStudyDate() {
        fun details(name:String,step:String,date:String)=f.card(name,"duplicate-labels","next","3")
            .replace("<a class=", "<p class='my-course__next'>Next: "+step+"</p>"+
                "<p class='my-course__meta'>Last: "+date+"</p><a class=")
        val a=details("Example former title","Old topic","Earlier day")
        val b=details("Example new title","Different topic","Later day")
        for(body in listOf(a+b,b+a)) {
            val item=courses(body).single()
            assertEquals("duplicate-labels",item.name)
            assertEquals("",item.next); assertEquals("",item.lastStudy)
            assertEquals(3 to 8,item.done to item.total)
            assertEquals(Site.ROOT+"/learn/duplicate-labels/next",item.resume)
        }
    }
    @Test fun agreedCourseIdentityStillBoundsSyntheticReadOnlyMetadataWhenLessonTargetsDiffer() {
        val first=f.card("Example",QuizFixture.slug,"first","4","4")
        val other=f.card("Example",QuizFixture.slug,"other","1","4")
        val lib=Library(LibraryState.Ready,courses(first+other))
        val reads=mutableListOf<String>()
        val ranks=Site.ROOT+RankFixture.path
        assertTrue(EnrolledQuizzes.load(lib,{true}) { reads+=it; QuizFixture.doc() } is QuizOverview)
        assertNotNull(EnrolledRanking.load(ranks,lib,{true}) { reads+=it; RankFixture.doc() })
        assertNull(EnrolledRanking.load(ranks.replace(QuizFixture.slug,"unrelated-course"),lib,{true}) {
            fail("A different course must not be read"); RankFixture.doc()
        })
        assertEquals(listOf(StudyRoutes.QUIZZES,ranks),reads)
    }
    @Test fun unsupportedOrHiddenOnlyRecordsDoNotBecomeConfirmedZero() {
        val hidden=f.card("Not shown","ghost-only","old","8",attributes="hidden")
        val routes=mutableListOf<String>()
        val library=Student.library { route -> routes+=route; EnrollmentHomeFixture.doc(hidden,route) }
        assertEquals(listOf(Student.MINE,Site.DASHBOARD),routes)
        assertEquals(LibraryState.Unavailable,library.status)
    }
    @Test fun anAdditionalMatchingCopyCannotOutvoteOneDisagreement() {
        val a=f.card("Example","duplicate-votes","next","1","2")
        val b=f.card("Example","duplicate-votes","next","2","4")
        for(html in listOf(a+b+b,b+a+b,b+b+a)) {
            val item=courses(html).single()
            assertFalse("Equal percentages do not establish an exact lesson count",item.hasKnownProgress)
            assertEquals(Site.ROOT+"/learn/duplicate-votes/next",item.resume)
        }
    }
    @Test fun actionAndLabelsBelongToTheirOwnVisibleCard() {
        val real=f.card("Example actual","duplicate-scoped","current","2")
        val hidden="<div hidden><h3 class='my-course__title'>Masked</h3>"+
            "<a class='my-course__cta' href='/learn/hidden-example/old'>Old</a></div>"
        val nested=f.card("Related card","unrelated-nested","other","8")
        val withNoise=real.replace("<h3",hidden+nested+"<h3")
        for(html in listOf(withNoise+real,real+withNoise)) {
            val item=courses(html).single()
            assertEquals("Example actual",item.name)
            assertEquals(2 to 8,item.done to item.total)
            assertEquals(Site.ROOT+"/learn/duplicate-scoped/current",item.resume)
        }
    }
    @Test fun mixedTypeActionsInTheSameVisibleSlotDoNotAdmitANewMembership() {
        val control=f.card("Example retained","confirmed-other","existing","1","4")
        for(knownFirst in listOf(true,false)) {
            val items=courses(control+f.mixed(knownFirst))
            assertEquals("Only the separate, unambiguous course belongs in All",listOf("Example retained"),items.map { it.name })
            val lib=Library(LibraryState.Ready,items)
            assertNull(EnrolledRanking.load(Site.ROOT+RankFixture.path,lib,{true}) {
                fail("Mixed action types must not authorize the unrelated ranking read"); RankFixture.doc()
            })
        }
    }
    @Test fun canonicalAlternativesAgreeOnTheCourseNotTheLessonAndExistingTitleFallbackWorks() {
        val card=f.card("Example same course","same-tier","one","2")
        val extra="<a class='my-course__cta' href='/learn/same-tier/two'>Other class</a>"
        val item=courses(card.replace("</article>",extra+"</article>")).single()
        assertEquals(2 to 8,item.done to item.total); assertEquals("",item.resume)
        val fallback=card.replace("href='/learn/same-tier/one'","href='/courses/example-preview'")
            .replace("Example same course</h3>","<a href='/learn/same-tier/from-title'>Example same course</a></h3>")
        assertEquals(Site.ROOT+"/learn/same-tier/from-title",courses(fallback).single().resume)
    }
}
