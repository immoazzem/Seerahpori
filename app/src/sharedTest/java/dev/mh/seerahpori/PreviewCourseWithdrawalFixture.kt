package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import org.jsoup.Jsoup
import org.junit.Assert.*
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

internal fun ComposeContentTestRule.checkPreviewCourseWithdrawal() {
    val parent=courses.first()
    val here=parent.preview(parent.samples[1])
    val origin=PreviewCourseLink(here,parent.url)
    val listed=PublicCourse(parent.url,"Published test course","","","","",false,"")
    val index=PublicCourseIndex(listOf(listed),emptyList())
    val row=PublicLesson("Open sample","2",true,here)
    // Inert synthetic metadata, parsed only. No frame, media or network request is made.
    val introDoc=Jsoup.parse("""<main><div class="container course-layout"><div class="course-main">
        <div class="course-media course-media--video"><iframe title="Published test course"
          src="https://iframe.mediadelivery.net/embed/123/11111111-1111-4111-8111-111111111111"></iframe></div>
        <header class="course-head"><h1 class="course-head__title">Published test course</h1></header>
        </div></div></main>""",parent.url)
    val intro=requireNotNull(PublicCourseIntroduction.read(parent.url,introDoc,PublicCourseDetails::activeControl))
    val detail=PublicCourseDetail(parent.url,listed.title,false,overview=listOf("Course overview","Another paragraph"),
        instructors=listOf(PublicInstructor("Teacher",biography=listOf("Teacher's current biography"))),
        modules=listOf(PublicModule("Module","",listOf(row))),primaryFreePreview=here,introduction=intro,relatedBundle=Site.ROOT+"/bundles/course-bundle")
    val live=AtomicBoolean(true)
    val reads=CopyOnWriteArrayList<String>()
    val launched=CopyOnWriteArrayList<String>()
    val restore=StateRestorationTester(this)
    restore.setContent { StudyTheme(true) {
        PreviewCourseReader(origin,{ launched.add("close") },{ launched.add(it) },
            { u ->
                require(u==here);reads.add("source")
                val anchor=if(live.get()) "<a href='"+parent.url+"'>কোর্সের বিস্তারিত দেখুন</a>" else ""
                Jsoup.parse("<main>"+anchor+"</main>",u)
            }, { reads.add("catalog");index }, { u->require(u==parent.url);reads.add("course");detail })
    } }
    fun tag(t:String)=onNodeWithTag(t)
    fun shown(t:String)=onAllNodesWithTag(t).fetchSemanticsNodes().isNotEmpty()
    fun await(t:String)=waitUntil(15000) { shown(t) }
    await("public-course-detail")
    val list=tag("public-course-detail")
    tag("course-primary-free-preview").assertDoesNotExist()
    tag("course-introduction").assertDoesNotExist()
    list.performScrollToNode(hasText("About Teacher"));onNodeWithText("About Teacher").performClick()
    list.performScrollToNode(hasText("Teacher's current biography"))
    list.performScrollToNode(hasText("Show lessons"));onNodeWithText("Show lessons").performClick()
    list.performScrollToNode(hasText("Free class"));onNodeWithText("Free class").assertIsDisplayed().assertHasNoClickAction()
    onNodeWithText("Watch free lesson").assertDoesNotExist()
    assertTrue(launched.isEmpty())
    list.performScrollToNode(hasText("Open official page ↗"))
    onNodeWithText("Open official page ↗").performClick()
    assertEquals(listOf(parent.url),launched.toList());launched.clear()
    live.set(false)
    restore.emulateSavedInstanceStateRestore()
    await("preview-course-unavailable")
    tag("public-course-detail").assertDoesNotExist()
    assertEquals(listOf("source","catalog","course","source"),reads.toList())
    assertTrue(launched.isEmpty())
    live.set(true);onNodeWithContentDescription("Refresh").performClick()
    await("public-course-detail")
    val before=reads.size
    live.set(false);onNodeWithContentDescription("Refresh").performClick()
    await("preview-course-unavailable");assertEquals(listOf("source"),reads.drop(before))
    tag("public-course-detail").assertDoesNotExist();assertTrue(launched.isEmpty())
    onNodeWithContentDescription("Back to lesson").performClick()
    assertEquals(listOf("close"),launched.toList())
}
