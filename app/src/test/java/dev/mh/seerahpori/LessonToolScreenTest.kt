package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LessonToolScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private fun tag(id:String)=ui.onNodeWithTag(id)
    private val calls=mutableListOf<String>()

    @Test fun offersOnlyAvailableToolsAndRefreshingDoesNotReplaceThePlayer() {
        ui.setContent { StudyTheme(true) {
            LessonScreen(fakeFirst,testBook(),false,null,Panel.Ready,Playback(15,600,connected=true),0,null,
                {},{},{calls.add("reload")},{calls.add(it.toString())},{_,_->},
                tools=listOf(LessonTool.Notes,LessonTool.Homework,LessonTool.Ask),
                refresh={calls.add("progress")},seek={calls.add("seek")})
        } }
        tag("tool-notes").assertIsDisplayed()
        tag("tool-homework").assertIsDisplayed()
        tag("tool-quiz").assertDoesNotExist()
        tag("tool-ask").assertExists()
        tag("take-note").assertIsDisplayed()
        tag("seek").assertExists()
        tag("refresh-progress").performClick()
        ui.runOnIdle {assertEquals(listOf("progress"),calls)}
    }

    @Test fun accountNoteRequiresConfirmationAndChecksTheReceipt() {
        ui.setContent { StudyTheme(true) {
            ToolContent("Sample",LessonTool.Notes,ToolSnapshot(canWrite=true),{},{},{}) { op,before,answer,_ ->
                calls.add(op+" "+answer.body)
                before.copy(entries=listOf(answer.body))
            }
        } }
        tag("review-submit").assertIsNotEnabled()
        tag("answer").performTextInput("Personal example")
        tag("review-submit").performClick()
        tag("cancel-action").performClick()
        ui.runOnIdle { assertTrue(calls.isEmpty()) }
        tag("review-submit").performClick()
        tag("confirm-action").performClick()
        tag("receipt").assertExists()
        tag("review-submit").assertIsNotEnabled()
        ui.runOnIdle { assertEquals(listOf("submit Personal example"),calls) }
    }

    @Test fun homeworkCanUseALinkAndAmbiguousResultsBlockReplay() {
        ui.setContent { StudyTheme(true) {
            ToolContent("Sample",LessonTool.Homework,ToolSnapshot(canWrite=true,task="Write a summary",linkAllowed=true),
                {},{},{}) { _,before,answer,_ -> calls.add(answer.link);before }
        } }
        tag("answer-link").performTextInput("file:///sample")
        tag("review-submit").assertIsNotEnabled()
        tag("answer-link").performTextReplacement("https://example.invalid/task")
        tag("review-submit").performScrollTo().performClick()
        tag("confirm-action").performClick()
        tag("check-result").assertExists()
        tag("review-submit").assertIsNotEnabled()
        ui.runOnIdle { assertEquals(listOf("https://example.invalid/task"),calls) }
    }

    @Test fun teacherQuestionDoesNotSendOnBack() {
        ui.setContent { StudyTheme(true) {
            ToolContent("Sample",LessonTool.Ask,ToolSnapshot(canWrite=true,entries=listOf("Previous reply")),
                {},{calls.add("exit")},{}) { op,before,_,_->calls.add(op);before }
        } }
        ui.onNodeWithText("Previous reply").assertExists()
        tag("answer").performTextInput("Sample question")
        ui.onNodeWithContentDescription("Back").performClick()
        tag("cancel-action").performClick()
        tag("answer").assertTextContains("Sample question")
        ui.onNodeWithContentDescription("Back").performClick()
        tag("confirm-action").performClick()
        ui.runOnIdle { assertEquals(listOf("exit"),calls) }
    }

    @Test fun quizDoesNotSubmitOnSelectionOrOnCancelledConfirmation() {
        val quiz=ToolSnapshot(question="Choose one",at=0,total=1,options=listOf("A","B"))
        ui.setContent { StudyTheme(true) {
            ToolContent("Sample",LessonTool.Quiz,quiz,{},{},{}) {op,before,_,index->
                calls.add(op)
                if(op=="select") before.copy(selected=index,submit=true)
                else ToolSnapshot(confirmed=true,result="Score 1/1")
            }
        } }
        tag("quiz-next").assertIsNotEnabled()
        tag("option-1").performClick()
        tag("option-1").assertIsSelected()
        tag("quiz-next").performScrollTo().performClick()
        tag("cancel-action").performClick()
        ui.runOnIdle { assertEquals(listOf("select"),calls) }
        tag("quiz-next").performClick()
        tag("confirm-action").performClick()
        ui.onNodeWithText("Score 1/1").assertExists()
        ui.runOnIdle { assertEquals(listOf("select","submit"),calls) }
    }
}
