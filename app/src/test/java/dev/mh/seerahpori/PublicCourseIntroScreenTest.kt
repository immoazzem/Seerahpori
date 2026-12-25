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
class PublicCourseIntroScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun removedIntroductionDoesNotStartAnSdkOrOpenAFreeLesson() {
        val url=courses.last().url; val published=AtomicBoolean(true); val opens=CopyOnWriteArrayList<String>()
        ui.setContent { StudyTheme(true) {
            PublicCourseCatalog({}, {opens.add(it)}, load={PublicCourseIndex(listOf(
                PublicCourse(url,"Walkthrough","","","","",false,"")),emptyList()) },
                loadDetail={u ->
                    val player=if(published.get()) """<div class="course-media course-media--video"><iframe title="Walkthrough" src="https://iframe.mediadelivery.net/embed/123/11111111-1111-4111-8111-111111111111?autoplay=false"></iframe></div>""" else ""
                    PublicCourseDetails.parse(u, Jsoup.parse("""<link rel="canonical" href="$u"><main><div class="container course-layout"><div class="course-main">$player<header class="course-head"><h1 class="course-head__title">Walkthrough</h1></header></div></div></main>""",u)) })
        } }
        fun tag(s:String)=ui.onNodeWithTag(s)
        fun await(s:String)=ui.waitUntil(15000){ui.onAllNodesWithTag(s).fetchSemanticsNodes().isNotEmpty()}
        await("public-course-search");ui.onNodeWithText("View details").performClick()
        await("public-course-detail")
        tag("course-introduction").assertExists().performClick()
        tag("course-intro-play").assertExists()
        tag("course-intro-native-surface").assertDoesNotExist()
        ui.runOnIdle {published.set(false);assertTrue(opens.isEmpty())}
        tag("course-intro-play").performClick()
        await("course-intro-unavailable")
        tag("course-intro-native-surface").assertDoesNotExist()
        tag("course-intro-official").performClick()
        ui.runOnIdle {assertEquals(listOf(url),opens.toList())}
    }
}
