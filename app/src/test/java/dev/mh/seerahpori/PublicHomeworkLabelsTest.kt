package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicHomeworkLabelsTest {
    private val course=courses.first()
    private val lesson=course.preview(course.samples.first())
    private val mark="<span class='curriculum__tag'>হোমওয়ার্ক</span>"
    private fun row(n:String,tag:String="",free:Boolean=false,extra:String="")=
        "<li class='curriculum__lesson"+(if(free) " is-free" else "")+"'><span class='curriculum__lesson-body'>"+
        "<span class='curriculum__lesson-no'>ক্লাস "+n+"</span><span class='curriculum__lesson-title'>Lesson "+n+"</span>"+tag+
        "</span>"+extra+(if(free) "<a class='curriculum__watch' href='"+lesson+"'>Watch</a>" else "")+"</li>"
    private fun parse(rows:String,meta:String="")=PublicCourseDetails.parse(course.url,Jsoup.parse(
        "<main><h1 class='course-head__title'>Example</h1><ul class='curriculum-stats'><li>58 homework</li></ul>"+
        "<details class='curriculum__module'><summary><span class='curriculum__title'>Module</span>"+
        "<span class='curriculum__meta'>"+meta+"</span></summary><ol class='curriculum__lessons'>"+rows+"</ol></details></main>",course.url)).modules.single().lessons

    @Test fun changingOnePublishedHomeworkLabelChangesOnlyThatRowWithoutGrantingAccess() {
        val plain=parse(row("1.1",free=true)+row("1.2")+row("1.3"))
        val marked=parse(row("1.1",mark,true)+row("1.2",mark)+row("1.3"))
        assertNotEquals("A published per-class homework mark was lost from the native model",plain[0],marked[0])
        assertNotEquals("A locked marked class should show its label too",plain[1],marked[1])
        assertEquals(plain[2],marked[2])
        assertEquals(listOf(true,true,false),marked.map { it.advertisesHomework })
        assertEquals(listOf(true,false,false),marked.map { it.free })
        assertEquals(listOf(lesson,null,null),marked.map { it.preview })
    }

    @Test fun hiddenAmbiguousOrUnrecognizedBadgesAreNotAssignments() {
        val plain=parse(row("1.2"))
        for(bad in listOf(mark+mark,mark.replace("curriculum__tag","curriculum__tag sr-only"),
            mark.replace("<span ","<span hidden "),mark.replace("<span ","<span aria-hidden='true' "),
            mark.replace("<span ","<span style='visibility: collapse' "),mark.replace("<span ","<span style='opacity:0' "),
            mark.replace("হোমওয়ার্ক","কুইজ"),mark.replace("হোমওয়ার্ক","<a href='/learn/example'>হোমওয়ার্ক</a>"),
            "<span>"+mark+"</span>")) {
            assertEquals("Unpublished, ambiguous, or unrelated marker",plain,parse(row("1.2",bad)))
        }
        assertEquals(plain,parse(row("1.2",extra=mark),"হোমওয়ার্ক"))
        assertEquals(plain,parse(row("1.2"),"58 homework"))
    }

    @Test fun decorativeIconIsNotRequiredTextAndCannotSupplyTheLabel() {
        val icon="<svg aria-hidden='true'><path d='M0 0'></path></svg>"
        val text=mark.replace("হোমওয়ার্ক",icon+"হোমওয়ার্ক")
        assertTrue(parse(row("1.2",text)).single().advertisesHomework)
        assertFalse(parse(row("1.2",mark.replace("হোমওয়ার্ক",icon))).single().advertisesHomework)
        assertFalse(parse(row("1.2",mark.replace("হোমওয়ার্ক","<svg aria-hidden='true'><text>হোমওয়ার্ক</text></svg>"))).single().advertisesHomework)
    }

    @Test fun markedOnlyOutlineKeepsEveryOriginalNumberAndNeverCreatesAFreeLink() {
        val lessons=parse(row("1.1",mark,true)+row("1.2")+row("1.3",mark))
        val modules=listOf(PublicModule("One","3",lessons),PublicModule("Two","1",listOf(lessons[1])))
        val marked=modules.mapNotNull { it.withHomeworkFilter(true) }
        assertEquals(listOf("One"),marked.map { it.title })
        assertEquals(listOf("ক্লাস 1.1","ক্লাস 1.3"),marked.single().lessons.map { it.number })
        assertEquals(listOf(lesson,null),marked.single().lessons.map { it.preview })
        assertTrue(marked.searchPublicLessons("১.২").isEmpty())
        assertEquals(lessons[2],marked.searchPublicLessons("১.৩").single().lessons.single())
        assertEquals(modules,modules.mapNotNull { it.withHomeworkFilter(false) })
    }

    @Test fun removedLabelDoesNotSurviveAReadOrMoveToItsNeighbor() {
        val a=parse(row("1.1",mark)+row("1.2"))
        val b=parse(row("1.1")+row("1.2",mark))
        val neither=parse(row("1.1")+row("1.2"))
        assertNotEquals(a[0],b[0]);assertNotEquals(a[1],b[1])
        assertEquals(neither[0],b[0]);assertEquals(neither[1],a[1])
    }
}
