package dev.mh.seerahpori

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.jsoup.nodes.Document

/** Separate back-stack entry. The classroom owns the only lesson decoder; this Activity
 * cannot select a new class, start another player, change an account, or enter a checkout. */
class PublicPreviewCourseActivity:ComponentActivity() {
    companion object { const val FROM="dev.mh.seerahpori.public-course.from" }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        val current=intent.getStringExtra(FROM)
        val parent=current?.let { Student.preview(it)?.url }
        if(current==null || parent==null) { finish();return }
        val origin=PreviewCourseLink(current,parent)
        val english=StudyStore(this).english
        enableEdgeToEdge()
        setContent { StudyTheme(english) {
            PreviewCourseReader(origin,::finish,{ target ->
                if(target==origin.parent && PublicCourseRoutes.detail(target)==target) openOutside(target,english)
            })
        } }
    }
}

private data class PreviewCourseReading(val course:PublicCourseDetail?)

@Composable
internal fun PreviewCourseReader(origin:PreviewCourseLink,close:()->Unit,official:(String)->Unit,
    loadPreview:(String)->Document=PublicCourseDetails::previewPage,
    catalog:()->PublicCourseIndex={PublicCourseCategories.load(Site.CATALOG)},
    detail:(String)->PublicCourseDetail=PublicCourseDetails::load) {
    var revision by remember(origin) { mutableIntStateOf(0) }
    Surface(Modifier.fillMaxSize(),color=Backdrop) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically) {
                IconAction(Glyph.BACK,tr("ক্লাসে ফিরুন","Back to lesson"),onClick=close)
                Label(tr("কোর্সের বিস্তারিত","Course details"),21,FontWeight.Bold,modifier=Modifier.weight(1f))
                IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh")) { revision++ }
            }
            Label(tr("ভিডিও দেখতে ক্লাসে ফিরে যান।","Go back to your lesson to continue watching."),
                13,color=Muted,modifier=Modifier.padding(horizontal=18.dp,vertical=4.dp))
            key(origin,revision) {
                Online(origin.current,{},{
                    PreviewCourseReading(origin.read(loadPreview,catalog,detail))
                }) { read ->
                    val course=read.course
                    if(course==null) {
                        Column(Modifier.padding(18.dp).testTag("preview-course-unavailable")) {
                            SummaryCard(tr("এই ক্লাসের কোর্সটি এখন যাচাই করা যাচ্ছে না।",
                                "This lesson’s course could not be verified."))
                        }
                    } else {
                        // The normal catalog keeps its links and media controls. While a classroom
                        // is underneath this reader, show the full information but never start a
                        // second SDK engine. The existing curriculum remains the way to change class.
                        PublicCourseDetailsPage(course,openPage={ u->if(u==origin.parent) official(u) },offerMedia=false)
                    }
                }
            }
        }
    }
}
