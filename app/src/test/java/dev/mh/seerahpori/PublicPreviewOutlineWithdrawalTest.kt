package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
class PublicPreviewOutlineWithdrawalTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun withdrawingAFreeOfferBetweenOpeningTheOutlineAndTappingItNeverSwitchesTheClassroom(){
        val c=courses.first()
        val current=c.preview(c.samples[1]);val other=c.preview(c.samples.first())
        val loads=AtomicInteger();var chosen="";var closed=false
        ui.setContent { StudyTheme(true) { PublicPreviewOutlineScreen(current,c.url,{chosen=it},{closed=true}) { url->
            check(url==c.url)
            val initial=loads.incrementAndGet()==1
            val rows=listOf(PublicLesson("Current","2.1",true,current),
                PublicLesson("Another class","1.1",initial,if(initial) other else null))
            PublicCourseDetail(c.url,"Published course",false,modules=listOf(PublicModule("First module","",rows)))
        } } }
        val tag="outline-play:"+other
        ui.waitUntil(15000){ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithTag(tag).performClick()
        ui.waitUntil(15000){ui.onAllNodesWithText("Could not verify this free preview. No lesson was opened.").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithTag(tag).assertDoesNotExist()
        ui.onNodeWithText("Another class").assertExists()
        ui.onNodeWithText("Outline only").assertExists()
        ui.runOnIdle { assertEquals(2,loads.get());assertEquals("",chosen);assertFalse(closed) }
    }
}
