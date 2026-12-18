package dev.mh.seerahpori

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "bn-rBD-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NavigationTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun capture(name: String) {
        ui.waitForIdle()
        ui.runOnIdle {
            val view = ui.activity.window.decorView
            val output = File("build/reports/screenshots", "$name.png")
            output.parentFile?.mkdirs()
            val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(image))
            output.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            image.recycle()
        }
    }

    @Test fun dashboardStartsOnlyInternalClassroom() {
        ui.onNodeWithTag("my-courses").assertIsDisplayed()
        capture("Home")
        ui.onNodeWithTag("my-courses").performClick()
        ui.runOnIdle {
            val intent = shadowOf(ui.activity).nextStartedActivity
            Assert.assertEquals(ClassroomActivity::class.java.name,intent.component?.className)
            Assert.assertEquals(Site.DASHBOARD,intent.getStringExtra(ClassroomActivity.URL))
        }
    }

    @Test fun sampleStartsInternalPlayer() {
        ui.onNodeWithTag("course-0").performClick()
        ui.onNodeWithTag("lesson-0").assertIsDisplayed()
        capture("Lessons")
        ui.onNodeWithTag("lesson-0").performClick()
        ui.runOnIdle {
            val intent: Intent = shadowOf(ui.activity).nextStartedActivity
            Assert.assertEquals(ClassroomActivity::class.java.name,intent.component?.className)
            val c = courses.first()
            Assert.assertEquals(c.preview(c.samples.first()),intent.getStringExtra(ClassroomActivity.URL))
        }
    }
    @Test fun languageAndNotes() {
        ui.onNodeWithText("EN").performClick()
        ui.onNodeWithText("My courses").assertIsDisplayed()
        capture("English")
        ui.onNodeWithTag("course-0").performClick()
        ui.onAllNodesWithContentDescription("Save").onFirst().performClick()
        ui.onNodeWithTag("notes").performTextInput("Return to this page")
        ui.onNodeWithText("Save").performClick()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("Saved").performClick()
        ui.onNodeWithText("Return to this page").assertIsDisplayed()
    }
}
