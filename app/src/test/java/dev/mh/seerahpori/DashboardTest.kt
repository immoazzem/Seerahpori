package dev.mh.seerahpori

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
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
class DashboardTest {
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
    private val primary=Enrollment("Seerah from basics to advanced",fakeFirst,"Life in Makkah",7,62,"21 December")
    private val other=Enrollment("Quran studies",Site.ROOT+"/learn/course-b/unit-2","",55,55)
    private val launches=mutableListOf<String>()
    private fun render(vararg items:Enrollment) {
        ui.setContent {
            StudyTheme(true) {
                Shell(emptyList(),null,false,Library(LibraryState.Ready,items.toList()),{},{launches.add(it)},{},{_,_->},{})
            }
        }
    }
    private fun tap(label:String)=ui.onNodeWithText(label).performClick()

    @Test fun profileNeverStartsFirstEnrollment() {
        render(primary,other)
        tap("Settings")
        tap("My account")
        ui.onNodeWithText("My account").assertExists()
        ui.runOnIdle { Assert.assertTrue(launches.isEmpty()) }
    }

    @Test fun emptyAccountMayStillHaveBooks() {
        render()
        ui.onNodeWithText("No enrolled courses found").assertExists()
        tap("Settings")
        tap("My account")
        ui.onNodeWithText("My account").assertExists()
        ui.runOnIdle { Assert.assertTrue(launches.isEmpty()) }
    }

    @Test fun secondGuideLeadsToCourseListThenSelectedEnrollment() {
        render(primary,other)
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("course-1"))
        ui.onNodeWithTag("course-1").performClick()
        ui.onNodeWithText("Sign in to see all the lessons in your course.").assertDoesNotExist()
        tap("Open my courses")
        ui.onNodeWithTag("course-list").assertExists()
        ui.runOnIdle { Assert.assertTrue(launches.isEmpty()) }
        tap("Completed · 1")
        ui.onNodeWithText(primary.name).assertDoesNotExist()
        ui.onNodeWithTag("enrolled-course").performClick()
        ui.runOnIdle { Assert.assertEquals(listOf(other.resume),launches) }
    }

    @Test fun profileIsMaskedUntilRequested() {
        val field=ProfileField("Email","student@example.invalid",true)
        ui.setContent { StudyTheme(true) { ProfilePage(Profile("Sample student","",listOf(field),""),Library()) {} } }
        ui.onNodeWithText(field.value).assertDoesNotExist()
        tap("Show details")
        ui.onNodeWithText(field.value).assertIsDisplayed()
        tap("Hide details")
        ui.onNodeWithText(field.value).assertDoesNotExist()
    }

    @Test fun signedInHomeKeepsContinue() {
        render(primary)
        capture("Dashboard")
        ui.onNodeWithTag("enrolled-course").performClick()
        ui.runOnIdle {Assert.assertEquals(listOf(primary.resume),launches)}
    }

    @Test fun bookSearchChecksTitleAuthorAndSource() {
        val shelf=listOf(
            StudyBook(StudyRoutes.SHELF+"/one","মক্কার ইতিহাস","লেখক এক","Seerah"),
            StudyBook(StudyRoutes.SHELF+"/two","Reading Arabic","Sample tutor","Quran studies"),
            StudyBook(StudyRoutes.SHELF+"/three","A journey to Madinah","Example author","Seerah"))
        ui.setContent {
            var query by remember { mutableStateOf("") }
            StudyTheme(true) { Surface(color=Backdrop) {
                Column {
                    Label("My books",24,modifier=Modifier.padding(18.dp))
                    AccountBookShelfList(AccountBookShelf(shelf),query,{query=it},{},{},{},{})
                }
            } }
        }
        capture("Library")
        val input=ui.onNodeWithTag("book-search")
        input.performTextInput("tutor")
        ui.onNodeWithText("Reading Arabic").assertExists()
        ui.onNodeWithText("A journey to Madinah").assertDoesNotExist()
        input.performTextReplacement("Madinah")
        ui.onNodeWithText("A journey to Madinah").assertExists()
        input.performTextReplacement("Seerah")
        ui.onNodeWithText("Reading Arabic").assertDoesNotExist()
        input.performTextReplacement("unknown")
        ui.onNodeWithText("No matching books").assertExists()
    }


    @Test fun publicCatalogSearchAndDetailAreNativeAndOfficialLinkIsExplicit() {
        val first=Site.BOOKS+"/sample-one"
        val second=Site.BOOKS+"/sample-two"
        val items=listOf(
            PublicBook(first,"Sample history","Author A",listOf("E-book"),"৳100","৳200",""),
            PublicBook(second,"Arabic grammar","Author B",listOf("E-book"),"Free","",""))
        val detail=PublicBookDetail(first,"Sample history","Author A","Test publisher",
            listOf("E-book"),listOf("24 pages"),listOf(BookPrice("E-book","৳100","৳200")),
            listOf("Introduction"))
        ui.setContent { StudyTheme(true) {
            PublicBookCatalog({}, {launches.add(it)}, {PublicBookShelf(items,null)}, {url->
                Assert.assertEquals(first,url)
                detail
            })
        } }
        ui.waitUntil(10000) { ui.onAllNodesWithTag("public-book-list").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithTag("public-book-search").performTextInput("history")
        ui.onNodeWithText("Arabic grammar").assertDoesNotExist()
        ui.onNodeWithText("Sample history").performClick()
        ui.waitUntil(10000) { ui.onAllNodesWithTag("public-book-detail").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Author · Author A").assertExists()
        ui.runOnIdle { Assert.assertTrue(launches.isEmpty()) }
        ui.onNodeWithText("Open official book page ↗").performClick()
        ui.runOnIdle { Assert.assertEquals(listOf(first),launches) }
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithTag("public-book-list").assertExists()
        ui.onNodeWithText("Arabic grammar").assertDoesNotExist()
    }

    @Test fun publicCourseCatalogFiltersAndOnlyOpensOfficialPageOnTap() {
        val first=Site.CATALOG+"/sample-course"
        val second=Site.ROOT+"/bundles/sample-bundle"
        val items=listOf(
            PublicCourse(first,"Sample history","Seerah","৳100","৳200","Offer",false,""),
            PublicCourse(second,"Arabic bundle","","৳300","","",true,"1 course + 2 books"))
        ui.setContent { StudyTheme(true) {
            PublicCourseCatalog({}, {launches.add(it)}, {url->
                Assert.assertEquals(Site.CATALOG,url)
                PublicCourseIndex(items,emptyList())
            }, {url ->
                Assert.assertEquals(first,url)
                PublicCourseDetail(first,"Sample history",false,category="Seerah",price="৳100",instructors=listOf(PublicInstructor("Teacher A")))
            })
        } }
        ui.waitUntil(10000) { ui.onAllNodesWithTag("public-course-list").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithTag("public-course-search").performTextInput("history")
        ui.onNodeWithText("Arabic bundle").assertDoesNotExist()
        ui.onNodeWithText("Sample history").assertExists()
        ui.runOnIdle { Assert.assertTrue(launches.isEmpty()) }
        ui.onNodeWithText("View details").performClick()
        ui.waitUntil(10000) { ui.onAllNodesWithTag("public-course-detail").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Instructor · Teacher A").assertExists()
        ui.runOnIdle { Assert.assertTrue(launches.isEmpty()) }
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Open official page ↗"))
        ui.onNodeWithText("Open official page ↗").performClick()
        ui.runOnIdle { Assert.assertEquals(listOf(first),launches) }
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithTag("public-course-list").assertExists()
        ui.onNodeWithText("Arabic bundle").assertDoesNotExist()
    }

    @Test fun publicHelpShowsNativeFaqWithoutLaunchingWebsite() {
        ui.setContent { StudyTheme(true) {
            PublicHelpPage({}, {launches.add(it)}) {
                PublicHelpInfo(listOf(PublicFaq("Example question?","Example answer.")),"+8801234567890","Example office")
            }
        } }
        ui.waitUntil(10000) { ui.onAllNodesWithText("Official contact").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Phone · +8801234567890").assertExists()
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Show answer"))
        ui.onNodeWithText("Show answer").performClick()
        ui.onNodeWithText("Example answer.").assertExists()
        ui.runOnIdle { Assert.assertTrue(launches.isEmpty()) }
    }

    @Test fun quizOpensMatchingClassAndNoSubmission() {
        val entry=QuizRow("Example quiz","৩.১",fakeFirst,"")
        val group=QuizGroup("Seerah",listOf("Score" to "9/10"),listOf(entry),StudyRoutes.RANKS)
        ui.setContent { StudyTheme(true) { CourseQuizzes(listOf(group),{launches.add(it)},{}) } }
        ui.onNodeWithText("Example quiz",substring=true).performClick()
        ui.runOnIdle {Assert.assertEquals(listOf(fakeFirst),launches)}
    }

    @Test fun filesPausePlayerAndPreserveSelectedClass() {
        var paused=false
        val book=testBook()
        val doc=StudyDocument("Sample lesson","https://drive.google.com/file/d/sample/view",null)
        ui.setContent { StudyTheme(true) {
            LessonScreen(fakeFirst,book,false,null,Panel.Ready,Playback(),0,null,
                {},{launches.add(it)},{},{paused=it==MediaAction.Pause},{_,_->},listOf(doc,doc.copy(title="Map")))
        } }
        ui.onNodeWithTag("lesson-resources").performClick()
        ui.onNodeWithText("Sample lesson").assertExists()
        ui.onNodeWithText("Map").assertExists()
        tap("Close")
        ui.onNodeWithText("Lesson 1 of 62").assertExists()
        ui.runOnIdle {Assert.assertTrue(paused);Assert.assertTrue(launches.isEmpty())}
    }

    @Test fun interruptedPdfTransferLeavesNoReadableFile() {
        val context=ui.activity
        fun documents()=context.cacheDir.listFiles().orEmpty().filter { it.name.startsWith("study-") }.toSet()
        val before=documents()
        var started=false
        Assert.assertThrows(java.io.InterruptedIOException::class.java) {
            StudyPdf.fromStream(context) { out ->
                started=true
                out.write("%PDF-1.4".toByteArray())
                Assert.assertEquals(before,documents())
                throw java.io.InterruptedIOException()
            }
        }
        Assert.assertTrue(started)
        Assert.assertEquals(before,documents())
    }

    @Test fun viewOnlyFileOffersDriveWithoutSavingOrPrinting() {
        val sample=StudyDocument("Sample lesson","https://drive.google.com/file/d/sample/view",null)
        ui.setContent { StudyTheme(true) { DocumentDialog(sample.title,{sample},{},{}) } }
        ui.waitUntil(10000) { ui.onAllNodesWithText("Open in Drive ↗").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Open in Drive ↗").assertIsDisplayed()
        ui.onNodeWithText("Save PDF",substring=true).assertDoesNotExist()
        ui.onNodeWithText("Print").assertDoesNotExist()
    }

    @Test fun publicPolicyShowsNativePreviewAndOfficialLinkIsExplicit() {
        ui.setContent { StudyTheme(true) {
            PublicServicesPage(Site.REFUND,{}, { launches.add(it) },loadPolicy={
                PublicPolicy(it,"Example refund policy","Sample introduction","Sample revision",
                    listOf(PolicySection("Example section",listOf("Sample guidance"))))
            })
        } }
        ui.waitUntil(10000) { ui.onAllNodesWithTag("public-policy").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Example refund policy").assertExists()
        ui.runOnIdle { Assert.assertTrue(launches.isEmpty()) }
        tap("Open official page ↗")
        ui.runOnIdle { Assert.assertEquals(listOf(Site.REFUND),launches) }
    }

    @Test fun publicPracticePreviewDoesNotSubmitAnAttempt() {
        ui.setContent { StudyTheme(true) {
            PublicServicesPage(Site.QUIZ,{}, { launches.add(it) },loadPractice={
                PracticeInfo("Example practice","Example preview",
                    listOf(PracticeOption("Mixed","Any",true),PracticeOption("Easy","Basic")),
                    listOf(PracticeOption("10 questions","Short",true)),"Account may be created or linked.")
            })
        } }
        ui.waitUntil(10000) { ui.onAllNodesWithTag("public-practice-preview").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Example practice").assertExists()
        ui.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Account may be created or linked."))
        ui.onNodeWithText("Account may be created or linked.").assertExists()
        ui.runOnIdle { Assert.assertTrue(launches.isEmpty()) }
        tap("Open official page ↗")
        ui.runOnIdle { Assert.assertEquals(listOf(Site.QUIZ),launches) }
    }

    @Test fun scholarshipDiscoverySwitchesTabsWithoutSubmittingAnApplication() {
        ui.setContent { StudyTheme(true) {
            var route by remember { mutableStateOf(Site.SCHOLARSHIP) }
            PublicDiscoveryPage(route,{}, { route=it }, { launches.add(it) }) { requested ->
                DiscoveryInfo(requested,if(requested==Site.SCHOLARSHIP) "Give preview" else "Receive preview",
                    "Example lead",listOf(DiscoveryCard("Example course","Example published eligibility","100")),emptyList())
            }
        } }
        ui.waitUntil(10000) { ui.onAllNodesWithText("Give preview").fetchSemanticsNodes().isNotEmpty() }
        tap("Receive")
        ui.waitUntil(10000) { ui.onAllNodesWithText("Receive preview").fetchSemanticsNodes().isNotEmpty() }
        ui.runOnIdle { Assert.assertTrue(launches.isEmpty()) }
        tap("Open official page ↗")
        ui.runOnIdle { Assert.assertEquals(listOf(Site.SCHOLARSHIP_APPLY),launches) }
    }
}
