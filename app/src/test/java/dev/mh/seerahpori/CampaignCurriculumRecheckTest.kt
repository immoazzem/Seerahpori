package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import java.time.Instant
import java.util.concurrent.atomic.AtomicReference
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
class CampaignCurriculumRecheckTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun rechecksBothPublishedPagesAndNeverOpensAReplacedOrWithdrawnSample() {
        val c=courses.single { it.slug=="quran-shikhi" }
        val hero=c.preview(c.samples[0]);val target=c.preview(c.samples[1])
        val r1=PublicLesson("First","ক্লাস ২.৭",true,null)
        val r2=PublicLesson("Chosen","ক্লাস ৩.৩",true,null)
        fun mod(vararg r:PublicLesson)=PublicModule("Module","",r.toList())
        val camp=CampaignInfo("Campaign","",emptyList(),emptyList(),hero,false,null,null,Instant.now(),curriculum=listOf(mod(r1,r2)))
        val good=PublicCourseDetail(c.url,"Course",false,modules=listOf(mod(r1.copy(preview=hero),r2.copy(preview=target))))
        val live=AtomicReference(camp);val current=AtomicReference(good)
        val opened=mutableListOf<String>()
        ui.setContent { StudyTheme(true) { CampaignCurriculumScreen({live.get()},{current.get()},{opened.add(it)},{}) } }
        val source="campaign-curriculum-play:"+target
        fun has(t:String)=ui.onAllNodesWithTag(t).fetchSemanticsNodes().isNotEmpty()
        fun await(t:String)=ui.waitUntil(12000){has(t)}
        await("campaign-curriculum-rows");ui.onNodeWithTag("campaign-curriculum-search").performTextReplacement("3.3")
        await(source)
        current.set(good.copy(modules=listOf(mod(r1.copy(preview=hero),r2.copy(preview=null,free=false)))))
        ui.onNodeWithTag(source).performClick();await("campaign-curriculum-changed")
        ui.onNodeWithTag(source).assertDoesNotExist();ui.onNodeWithText("Chosen").assertExists()
        ui.runOnIdle { assertTrue(opened.isEmpty()) }
        current.set(good);ui.onNodeWithContentDescription("Refresh").performClick();await(source)
        live.set(camp.copy(curriculum=listOf(mod(r1,r2.copy(title="A different lesson")))))
        ui.onNodeWithTag(source).performClick();await("campaign-curriculum-changed")
        ui.onNodeWithTag(source).assertDoesNotExist();ui.onNodeWithText("A different lesson").assertExists()
        ui.runOnIdle { assertTrue(opened.isEmpty()) }
        live.set(camp);ui.onNodeWithContentDescription("Refresh").performClick();await(source)
        ui.onNodeWithTag(source).performClick();ui.waitUntil(12000){opened==listOf(target)}
    }
}
