package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.common.DeviceInfo
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.VideoSize
import java.lang.reflect.Proxy
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LessonQualityReadoutTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private var maxW=Int.MAX_VALUE
    private var maxH=Int.MAX_VALUE
    private var reported=VideoSize(640,360)
    private var remote=false
    private val player:Player by lazy {
        Proxy.newProxyInstance(Player::class.java.classLoader,arrayOf(Player::class.java)) { _,method,_ ->
            when(method.name) {
                "getDeviceInfo" -> DeviceInfo.Builder(if(remote) DeviceInfo.PLAYBACK_TYPE_REMOTE else DeviceInfo.PLAYBACK_TYPE_LOCAL).build()
                "getTrackSelectionParameters" -> TrackSelectionParameters.Builder(ui.activity).setMaxVideoSize(maxW,maxH).build()
                "getVideoSize" -> reported
                else -> error("Unexpected player access: "+method.name)
            }
        } as Player
    }
    private fun sample()=LessonQualityReadout.from(player)
    @Test fun differentEffectiveCeilingAndReportedSizePersistSeparatelyAcrossManualAndUncapped() {
        val state=mutableStateOf(Playback(connected=true,duration=120,quality=sample()))
        val panel=mutableStateOf(Panel.NativeReady)
        val course=dev.mh.seerahpori.courses[0]
        ui.setContent { StudyTheme(true) {
            LessonScreen(link=course.preview(course.samples.first()),book=Student.free(course,true),listError=false,
                media=null,panel=panel.value,p=state.value,resumeAt=0,saved=null,close={},select={},retry={},action={},save={_,_->})
        } }
        fun expect(limit:String,size:String) {
            ui.onNodeWithTag("quality-limit").assertTextEquals("Resolution limit: "+limit)
            ui.onNodeWithTag("quality-reported").assertTextEquals("Player-reported size: "+size)
        }
        expect("No fixed limit","640 × 360")
        ui.runOnIdle { maxW=426;maxH=240;state.value=state.value.copy(quality=sample()) }
        expect("426 × 240","640 × 360")
        ui.runOnIdle { reported=VideoSize(426,240);state.value=state.value.copy(quality=sample()) }
        expect("426 × 240","426 × 240")
        ui.runOnIdle { maxW=Int.MAX_VALUE;maxH=Int.MAX_VALUE;state.value=state.value.copy(quality=sample()) }
        expect("No fixed limit","426 × 240")
        ui.runOnIdle { reported=VideoSize.UNKNOWN;state.value=state.value.copy(quality=sample()) }
        expect("No fixed limit","Not reported")
        ui.runOnIdle { panel.value=Panel.Ready }
        ui.onNodeWithTag("quality-limit").assertDoesNotExist()
        ui.onNodeWithTag("quality-reported").assertDoesNotExist()
    }
    @Test fun bengaliReportsTheMismatchAndRemovesStaleLocalReadingsWhenRemote() {
        maxW=426;maxH=240
        val state=mutableStateOf(Playback(connected=true,duration=120,quality=sample()))
        val course=dev.mh.seerahpori.courses[0]
        ui.setContent { StudyTheme(false) {
            LessonScreen(link=course.preview(course.samples.first()),book=Student.free(course,false),listError=false,
                media=null,panel=Panel.NativeReady,p=state.value,resumeAt=0,saved=null,close={},select={},retry={},action={},save={_,_->})
        } }
        ui.onNodeWithTag("quality-limit").assertTextEquals("রেজোলিউশনের সীমা: ৪২৬ × ২৪০")
        ui.onNodeWithTag("quality-reported").assertTextEquals("প্লেয়ারের দেখানো মাপ: ৬৪০ × ৩৬০")
        ui.runOnIdle { remote=true;state.value=state.value.copy(quality=sample()) }
        ui.onNodeWithTag("quality-limit").assertDoesNotExist()
        ui.onNodeWithTag("quality-reported").assertDoesNotExist()
    }
}
