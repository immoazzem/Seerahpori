package dev.mh.seerahpori

import androidx.activity.ComponentActivity
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Exercise the production classroom Notes button and EditPage, not a player or a provider session.
 * The restoration harness replaces the Compose tree; the two launcher tests separately recreate a real Activity. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ClassroomBookmarkDraftScreenTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private val sampleCourse:Course=dev.mh.seerahpori.courses[0]
    private val firstPreview:String=sampleCourse.preview(sampleCourse.samples[0])
    private val secondPreview:String=sampleCourse.preview(sampleCourse.samples[1])
    // The hosting Activity supplies a fresh route at recreation; changing this ordinary field
    // here does not recompose the old tree before the harness has saved it.
    private var route:String=firstPreview
    private var epoch=0
    private var shownBookmark:Page?=null
    private val writes=mutableListOf<Page>()
    private val actions=mutableListOf<MediaAction>()
    private fun title()=ui.onNode(hasSetTextAction() and !hasTestTag("notes"))
    private fun note()=ui.onNodeWithTag("notes")
    private fun open()=ui.onNodeWithTag("take-note").performClick()
    private fun begin():StateRestorationTester {
        val restore=StateRestorationTester(ui)
        restore.setContent { StudyTheme(true) { key(epoch) {
            LessonScreen(link=route,book=Student.preview(route)?.let { Student.free(it,true) },listError=false,
                media=null,panel=Panel.NativeIdle,p=Playback(),resumeAt=0,saved=shownBookmark,
                close={error("No close")},select={error("No navigation")},retry={error("No network")},
                action={actions.add(it)},save={item,remove->check(!remove);writes.add(item)})
        } } }
        open()
        title().performTextReplacement("Local classroom draft")
        note().performTextReplacement("First line\nদ্বিতীয় লাইন")
        assertTrue(writes.isEmpty())
        return restore
    }
    @Test fun samePublicLessonRestoresTheDraftAndOnlySaveCommits() {
        val restore=begin()
        restore.emulateSavedInstanceStateRestore()
        assertEquals("Same public lesson lost its local Notes editor during Compose restoration",1,
            ui.onAllNodesWithTag("notes").fetchSemanticsNodes().size)
        title().assertTextEquals("Local classroom draft")
        note().assertTextEquals("First line\nদ্বিতীয় লাইন")
        assertTrue(writes.isEmpty())
        ui.onNode(hasText("Save") and hasClickAction()).performClick()
        assertEquals(listOf(Page(firstPreview,"Local classroom draft","First line\nদ্বিতীয় লাইন")),writes)
        assertEquals(listOf(MediaAction.Pause),actions)
    }
    @Test fun changedPublicLessonDoesNotAdoptTheFirstLessonsDraftOnReopen() {
        val restore=begin()
        route=secondPreview
        restore.emulateSavedInstanceStateRestore()
        note().assertDoesNotExist()
        open()
        title().assertTextEquals(sampleCourse.samples[1].en)
        assertEquals("",note().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        assertTrue(writes.isEmpty())
    }
    @Test fun unverifiedAccountContextDoesNotReopenOrExposeAnOldClassroomDraft() {
        // Invented route, no syllabus, identity, cookie, transport, SDK, media or private content.
        route=Site.ROOT+"/learn/invented-course/invented-lesson"
        val restore=begin()
        // A newly created host need not have a different epoch number. No owner is re-established.
        restore.emulateSavedInstanceStateRestore()
        note().assertDoesNotExist()
        open()
        title().assertTextEquals("Lesson")
        assertEquals("",note().fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        assertTrue(writes.isEmpty())
    }

    @Test fun removedExistingPublicBookmarkDoesNotBecomeANewClassroomDraft() {
        shownBookmark=Page(firstPreview,"Old saved public title","Old committed words")
        val restore=begin()
        shownBookmark=null
        restore.emulateSavedInstanceStateRestore()
        assertEquals("Classroom restored a removed saved public bookmark as a new draft",0,
            ui.onAllNodesWithTag("notes").fetchSemanticsNodes().size)
        assertTrue(writes.isEmpty())
        val replacement=Page(firstPreview,"Independent replacement","Replacement words")
        shownBookmark=replacement
        restore.emulateSavedInstanceStateRestore()
        note().assertDoesNotExist()
        open()
        title().assertTextEquals(replacement.title)
        note().assertTextEquals(replacement.note)
        assertTrue(writes.isEmpty())
    }
}
