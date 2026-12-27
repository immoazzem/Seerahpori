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
import org.robolectric.annotation.GraphicsMode

class EnrollmentProgressEvidenceTest {
    private val f=ProgressFixture
    private fun read(body:String)=Student.library { route ->
        check(route==Student.MINE)
        EnrollmentHomeFixture.doc(f.card("Example retained course","example-retained",body),route)
    }.also { assertEquals(LibraryState.Ready,it.status) }.courses.single()
    private fun assertUnknown(label:String,body:String) {
        val item=read(body)
        assertEquals("Example retained course",item.name)
        assertEquals(Site.ROOT+"/learn/example-retained/example",item.resume)
        assertFalse(label+" was converted to "+item.done+"/"+item.total,item.total>0 && item.done in 0..item.total)
    }
    @Test fun impossibleOrPartialNumbersDoNotBecomeRealProgress() {
        val inputs=listOf(f.pair("9","8"),f.pair("-1","8"),f.pair("2.5","8"),f.pair("2147483648","9"),
            f.pair("2","2147483648"),f.pair("2","0"),f.row("2/8/10 ক্লাস সম্পন্ন"),"")
        inputs.forEachIndexed { i,body -> assertUnknown("Unusable pair #"+i,body) }
    }
    @Test fun previousHiddenOrDifferentMeasuresCannotSupplyCompletedLessonCounts() {
        val inputs=listOf(f.pair("2","4")+f.pair("4","4"),f.row("<span hidden>4/4 ক্লাস সম্পন্ন</span>"),
            f.row("4/4 ক্লাস সম্পন্ন","aria-hidden='true'"),"<div style='display: none'>"+f.pair("4","4")+"</div>",
            f.row("4/4 quizzes completed"),f.row("<span>4</span><strong>/4 ক্লাস সম্পন্ন</strong>"),f.row("2/4 ক্লাস সম্পন্ন 4/4 ক্লাস সম্পন্ন"),
            f.pair("2","4","100"),f.pair("4","4","0"))
        inputs.forEachIndexed { i,body -> assertUnknown("Ambiguous evidence #"+i,body) }
    }
    @Test fun progressBelongsToThisCardAndToItsVisibleCurrentRow() {
        assertUnknown("Related course", "<section class='my-course'>"+f.pair("8","8")+"</section>")
        val usable = read("<div hidden>"+f.pair("8","8")+"</div>"+f.pair("1","4","25"))
        assertEquals(1,usable.done); assertEquals(4,usable.total)
    }
    @Test fun zeroPartialAndCompleteAcceptBengaliAndWesternDigits() {
        val fixtures=listOf(Triple(f.pair("০","৫","০"),0,5),Triple(f.pair("২","৫০","৪"),2,50),
            Triple(f.pair("1","3","33"),1,3),Triple(f.pair("2","3","67"),2,3),
            Triple(f.pair("৮","৮","১০০"),8,8),Triple(f.row("3/11 lessons completed"),3,11))
        for((body,done,total) in fixtures) read(body).let {
            assertEquals(done,it.done); assertEquals(total,it.total)
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="en-rUS-w412dp-h892dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CourseProgressFilterTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun allRetainsUnknownButNeitherNamedFilterClaimsThem() {
        val f=ProgressFixture
        val lib=Student.library { EnrollmentHomeFixture.doc(f.html(),it) }
        val opened=mutableListOf<String>()
        ui.setContent { StudyTheme(true) { MyCourses(lib,{opened.add(it)},{emptyList()}) } }
        ui.onNodeWithText("All · 5").assertExists()
        ui.onNodeWithTag("course-list").performScrollToNode(hasText(f.inconsistent))
        ui.onNode(hasTestTag("enrolled-course") and hasText(f.inconsistent)).assert(hasText("Progress unavailable"))
        ui.onNodeWithTag("course-list").performScrollToIndex(0)
        ui.onNodeWithText("Ongoing · 2").performClick()
        ui.onNodeWithTag("course-list").performScrollToNode(hasText(f.fresh))
        ui.onNodeWithText(f.fresh).assertExists()
        ui.onNodeWithTag("course-list").performScrollToIndex(0)
        ui.onNodeWithText("Completed · 1").performClick()
        ui.onNodeWithText(f.finished).assertExists()
        ui.onNodeWithText(f.inconsistent).assertDoesNotExist()
        ui.runOnIdle { assertTrue(opened.isEmpty()) }
    }
}
