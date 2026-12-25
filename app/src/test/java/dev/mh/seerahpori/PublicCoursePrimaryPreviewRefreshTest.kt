package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PublicCoursePrimaryPreviewRefreshTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun refreshedCourseRemovesShortcutEvenIfTheLessonStillAppearsInItsOutline() {
        val course=courses.last(); val target=course.preview(course.samples.last())
        val hasAction=AtomicBoolean(true); val opens=CopyOnWriteArrayList<String>()
        ui.setContent { StudyTheme(true) {
            PublicCourseCatalog({},{opens.add(it)},load={ PublicCourseIndex(listOf(
                PublicCourse(course.url,"Walkthrough","","","","",false,"")),emptyList()) },
                loadDetail={u -> PublicCourseDetails.parse(u,Jsoup.parse("""<main><div class="container course-layout"><div class="course-main">
                    <p class="enrolled-count">${if(hasAction.get()) "<a class='enrolled-count__free' href='$target'>৫টি ফ্রি ক্লাস দেখুন</a>" else ""}</p>
                    <header class="course-head"><h1 class="course-head__title">Walkthrough</h1></header>
                    <section class="course-block"><details class="curriculum__module"><summary class="curriculum__title">Curriculum module</summary>
                    <ol><li class="curriculum__lesson is-free"><span class="curriculum__lesson-title">Published sample</span>
                    <a class="curriculum__watch" href="$target">Published preview</a></li></ol></details></section></div></div></main>""")) })
        } }
        fun tag(s:String)=ui.onNodeWithTag(s)
        fun waitTag(s:String)=ui.waitUntil(15000){ui.onAllNodesWithTag(s).fetchSemanticsNodes().isNotEmpty()}
        waitTag("public-course-search");ui.onNodeWithText("View details").performClick()
        waitTag("public-course-detail")
        tag("public-course-detail").performScrollToNode(hasTestTag("course-primary-free-preview"))
        ui.runOnIdle {assertTrue(opens.isEmpty())};tag("course-primary-free-preview").performClick()
        ui.runOnIdle {assertEquals(listOf(target),opens.toList());hasAction.set(false)}
        ui.onNodeWithContentDescription("Refresh").performClick();waitTag("public-course-detail")
        ui.onNodeWithText("Walkthrough").assertExists()
        tag("course-primary-free-preview").assertDoesNotExist()
        tag("public-course-detail").performScrollToNode(hasText("Show lessons"))
        ui.onNodeWithText("Show lessons").performClick()
        tag("public-course-detail").performScrollToNode(hasText("Watch free lesson"))
        ui.onNodeWithText("Watch free lesson").performClick()
        ui.runOnIdle {assertEquals(listOf(target,target),opens.toList())}
    }
}
