package dev.mh.seerahpori

import android.os.Bundle
import android.content.Context
import android.media.AudioManager
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.media3.common.util.UnstableApi
import net.bunny.bunnystreamplayer.ui.widget.BunnyPlayerView
import net.bunny.bunnystreamplayer.ui.BunnyStreamPlayer
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CampaignIntroDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @Test fun campaignIntroDecodesSeparatelyFromFreeClassAndBackRestoresSearch() {
        fun await(tag:String)=ui.waitUntil(35000){ui.activityRule.scenario.instructorFrame(tag)}
        fun jump(list:String,matcher:SemanticsMatcher)=ui.onNodeWithTag(list).performScrollToNode(matcher)
        fun gotoText(list:String,text:String) {jump(list,hasText(text));ui.onNodeWithText(text).assertExists()}
        fun back()=ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        val query="কমপ্লিট লার্নিং বান্ডেল"
        ui.onNodeWithTag("home-list").performScrollToNode(hasText("All courses"));ui.onNodeWithText("All courses").performClick()
        await("public-course-search");ui.onNodeWithTag("public-course-search").performTextInput(query)
        jump("public-course-list",hasText("View details"));ui.onNodeWithText("View details").performClick()
        await("public-course-detail");jump("public-course-detail",hasTestTag("view-campaign"));ui.onNodeWithTag("view-campaign").performClick();await("campaign-list")
        jump("campaign-list",hasTestTag("campaign-preview"));ui.onNodeWithTag("campaign-preview").assertHasClickAction()
        jump("campaign-list",hasTestTag("campaign-intro"));ui.onNodeWithTag("campaign-intro").performClick()
        ui.onNodeWithTag("course-intro-native-surface").assertDoesNotExist()
        ui.onNodeWithTag("course-intro-play").performClick()
        ui.waitUntil(80000){ui.onAllNodesWithTag("course-intro-playing").fetchSemanticsNodes().isNotEmpty()}
        verifyVolume()
        ui.onNodeWithTag("course-intro-close").performClick();await("campaign-list")
        ui.waitUntil(5000){ui.runOnUiThread{findPlayer()==null}}
        ui.onNodeWithTag("course-intro-native-surface").assertDoesNotExist()
        back();await("public-course-detail");back();await("public-course-search")
        ui.onNodeWithTag("public-course-search").assertTextContains(query)
    }

    private fun <T:View> find(root:View, type:Class<T>):T? {
        if(type.isInstance(root)) return type.cast(root)
        if(root is ViewGroup) for(i in 0 until root.childCount) find(root.getChildAt(i),type)?.let{return it}
        return null
    }
    private fun findPlayer():BunnyStreamPlayer?=WindowInspector.getGlobalWindowViews()
        .firstNotNullOfOrNull{find(it,BunnyStreamPlayer::class.java)}

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun verifyVolume() {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val audio=ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val phoneVolume=audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val surface=ui.runOnUiThread{
            requireNotNull(findPlayer()).findViewById<BunnyPlayerView>(net.bunny.player.R.id.player_view)
        }
        val player=ui.runOnUiThread{requireNotNull(surface.player)}
        val sdk=ui.runOnUiThread{requireNotNull(surface.bunnyPlayer)}
        fun read():Pair<Float,Long> = ui.runOnUiThread{
            assertSame(player,surface.player)
            assertEquals(sdk.getVolume(),player.volume,.001f)
            assertEquals(phoneVolume,audio.getStreamVolume(AudioManager.STREAM_MUSIC))
            player.volume to player.currentPosition
        }
        assertTrue("Provider enables volume",ui.runOnUiThread{sdk.playerSettings?.volumeEnabled==true})
        val (initial,before)=read()
        assertEquals("Fresh provider-authorized introduction should start at unity",1f,initial,.001f)
        fun set(percent:Float,expected:Float) {
            ui.onNodeWithTag("intro-volume").performSemanticsAction(SemanticsActions.SetProgress){it(percent)}
            ui.waitUntil(6000){kotlin.math.abs(read().first-expected)<.01f}
        }
        set(35f,.35f)
        ui.waitUntil(7000){read().second>before+1000L}
        val advancing=read().second
        set(0f,0f)
        set(75f,.75f)
        val mute=ui.runOnUiThread{
            val id=ctx.resources.getIdentifier("bunny_mute","id",ctx.packageName)
            requireNotNull(surface.findViewById<View>(id))
        }
        ui.runOnUiThread{assertTrue(mute.performClick())}
        ui.waitUntil(6000){read().first==0f}
        ui.runOnUiThread{assertTrue(mute.performClick())}
        ui.waitUntil(6000){kotlin.math.abs(read().first-.75f)<.01f}
        InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply{
            putString("stream","\nCampaign intro: Media3 gain 1 -> .35 -> 0 -> .75; SDK mute/unmute restored .75, phone media volume stayed $phoneVolume, SDK clock $before -> $advancing ms.\n")
        })
    }
}
