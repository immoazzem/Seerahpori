package dev.mh.seerahpori

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NativeLessonTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private fun capture(name:String) {
        ui.waitForIdle()
        ui.runOnIdle {
            val view=ui.activity.window.decorView
            val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val file=File("build/reports/screenshots",name+".png")
            file.parentFile?.mkdirs()
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
            bitmap.recycle()
        }
    }
    @Test fun enrollmentTargetsContinueLink() {
        val item=Enrollment("সীরাহ শিক্ষা",fakeFirst,"প্রথম পাঠ",2,30)
        var tapped=false
        ui.setContent { StudyTheme(false) { Surface(color=Backdrop) {
            Box(Modifier.fillMaxWidth().padding(16.dp)){ EnrolledCard(item) { tapped=true } }
        } } }
        ui.onNodeWithTag("enrolled-course").performClick()
        ui.runOnIdle { Assert.assertTrue(tapped) }
    }
    @Test fun nativeControlsAndCrossModuleSearch() {
        val book=testBook()
        var command:MediaAction?=null
        var saved:Page?=null
        ui.setContent {
            var link by remember { mutableStateOf(fakeFirst) }
            StudyTheme(true) {
                LessonScreen(link,book,false,null,Panel.Ready,Playback(15,600,1f,true),0,null,
                    {},{link=it},{},{command=it},{p,_->saved=p})
            }
        }
        ui.onNodeWithTag("previous").assertIsNotEnabled()
        ui.onNodeWithTag("next").performClick()
        ui.onNodeWithText("Lesson 2 of 62").assertIsDisplayed()
        ui.onNodeWithText("+10 s").performClick()
        ui.runOnIdle { Assert.assertEquals(MediaAction.ForwardTen,command) }
        ui.onNodeWithContentDescription("Bookmark").performClick()
        ui.runOnIdle { Assert.assertEquals(book.all[1].link,saved?.link) }
        ui.onNodeWithTag("search-lessons").performClick()
        ui.onNodeWithTag("search-field").performTextInput("Lesson 61")
        capture("NativeSearch")
        ui.onAllNodesWithText("Lesson 61").onLast().performClick()
        ui.onNodeWithText("Lesson 61 of 62").assertIsDisplayed()
        ui.onNodeWithTag("next").performClick()
        ui.onNodeWithTag("next").assertIsNotEnabled()
        ui.onNodeWithTag("previous").performClick()
        ui.onNodeWithText("Lesson 61 of 62").assertIsDisplayed()
    }
    @Test fun nativePlayPauseAndReloadWorkEvenWithoutTouchingTheFrame() {
        var playing by mutableStateOf(false)
        var reloads=0
        val book=testBook()
        ui.setContent { StudyTheme(true) {
            LessonScreen(fakeFirst,book,false,null,Panel.Ready,
                Playback(0,403,connected=true,visible=true,playing=playing),0,null,
                {},{},{reloads++},{playing=it==MediaAction.Play},{_,_->})
        } }
        ui.onNodeWithTag("play-pause").assertIsDisplayed().performClick()
        ui.onNodeWithText("Pause").assertIsDisplayed().performClick()
        ui.runOnIdle { Assert.assertFalse(playing) }
        ui.onNodeWithContentDescription("Reload player").performClick()
        ui.runOnIdle { Assert.assertEquals(1,reloads) }
    }
    @Test fun slowPlayerGivesRecoveryControlsAndKeepsTheClassList() {
        var status by mutableStateOf(Panel.Connecting)
        var tapped:MediaAction?=null
        var retries=0
        val book=testBook()
        ui.setContent { StudyTheme(true) {
            LessonScreen(fakeFirst,book,false,null,status,Playback(),0,null,
                {},{},{retries++},{tapped=it},{_,_->})
        } }
        ui.onNodeWithText("Starting video player…").assertIsDisplayed()
        ui.runOnIdle {status=Panel.Slow}
        ui.onNodeWithTag("curriculum").assertIsDisplayed()
        ui.onNodeWithText("Show player").performClick()
        ui.runOnIdle { Assert.assertEquals(MediaAction.Show,tapped); status=Panel.Denied }
        ui.onNodeWithText("Video access was denied").assertIsDisplayed()
        ui.onNodeWithTag("retry-player").performClick()
        ui.runOnIdle { Assert.assertEquals(1,retries) }
    }
    @Test fun fullscreenResizesOneAttachedVideoInsteadOfCreatingAnotherPlayer() {
        var full by mutableStateOf(false)
        val actualView=android.view.View(ui.activity)
        var detached=0
        actualView.addOnAttachStateChangeListener(object:android.view.View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v:android.view.View) {}
            override fun onViewDetachedFromWindow(v:android.view.View) {detached++}
        })
        ui.setContent { StudyTheme(true) {
            LessonScreen(fakeFirst,testBook(),false,actualView,Panel.NativeReady,
                Playback(44,600,connected=true,visible=true,playing=false),0,null,
                {},{},{},{},{_,_->},seek={},nativeFullscreen=full)
        } }
        ui.onNodeWithTag("seek").assertIsDisplayed()
        val inlineHeight=ui.onNodeWithTag("video-panel").fetchSemanticsNode().boundsInRoot.height
        ui.runOnIdle {full=true}
        ui.onNodeWithTag("seek").assertDoesNotExist()
        val expanded=ui.onNodeWithTag("video-panel").fetchSemanticsNode().boundsInRoot.height
        Assert.assertTrue("Video must use the screen, not the inline tile",expanded>inlineHeight*2f)
        ui.runOnIdle {Assert.assertTrue(actualView.isAttachedToWindow);full=false}
        ui.onNodeWithTag("seek").assertIsDisplayed()
        ui.runOnIdle {Assert.assertTrue(actualView.isAttachedToWindow);Assert.assertEquals(0,detached)}
    }
    @Test fun compactClassroomGivesTheScrubberItsOwnUsableTrack() {
        var at=4
        ui.setContent { StudyTheme(true) {
            Box(Modifier.width(320.dp).fillMaxHeight()) {
                LessonScreen(fakeFirst,testBook(),false,null,Panel.NativeReady,
                    Playback(4,600,connected=true,visible=true,playing=false),0,null,
                    {},{},{},{},{_,_->}, seek={at=it})
            }
        } }
        val slider=ui.onNodeWithTag("seek").assertIsDisplayed()
        val panel=ui.onNodeWithTag("video-panel").fetchSemanticsNode().boundsInRoot
        val track=slider.fetchSemanticsNode().boundsInRoot
        Assert.assertTrue("Compact layout needs a separate full-width track rather than a clipped transport-row slider",
            track.width >= panel.width*.77f)
        slider.performTouchInput {
            swipe(Offset(width*.10f,centerY),Offset(width*.38f,centerY),240)
        }
        ui.runOnIdle { Assert.assertTrue("Gesture must finish by committing a nonzero seek, was $at",at in 150..280) }
    }
    @Test fun timestampAndRecovery() {
        val data=Playback.read("""{"seconds":103.6,"duration":1120,"rate":1.5,"connected":true}""")!!
        Assert.assertEquals("1:43",clock(data.seconds))
        val store=StudyStore(ui.activity)
        store.savePosition(fakeFirst,data.seconds)
        Assert.assertEquals(103,StudyStore(ui.activity).position(fakeFirst))
        store.clearPosition()
        Assert.assertEquals(0,store.position(fakeFirst))
        Assert.assertNull(Playback.read("null"))
    }

    @Test fun androidPlayerCanStartResumeOrSwitch() {
        var status by mutableStateOf(Panel.NativeIdle)
        var tapped:MediaAction?=null
        val book=testBook()
        ui.setContent { StudyTheme(true) {
            LessonScreen(fakeFirst,book,false,null,status,Playback(),45,null,
                {},{},{},{tapped=it},{_,_->})
        } }
        ui.onNodeWithText("Android player").assertIsDisplayed()
        ui.onNodeWithText("Resume at 0:45").performClick()
        ui.runOnIdle { Assert.assertEquals(MediaAction.Resume,tapped) }
        ui.onNodeWithTag("start-android-video").performClick()
        ui.runOnIdle { Assert.assertEquals(MediaAction.Play,tapped); status=Panel.NativeError }
        ui.onNodeWithText("Android playback failed").assertIsDisplayed()
        ui.onNodeWithText("Course player").performClick()
        ui.runOnIdle { Assert.assertEquals(MediaAction.Embedded,tapped) }
    }
}
