package dev.mh.seerahpori

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

@Composable
internal fun PublicCardSummary(course:PublicCourse,expanded:Boolean,onToggle:()->Unit) {
    if(course.summary.isEmpty()) return
    val short=remember(course.summary) { PublicCardSummaries.compact(course.summary) }
    val text=if(expanded) course.summary else short
    val key=course.url.substringAfterLast('/')
    // Keep the disclosure above the changing text: a second tap stays on the same control.
    if(short!=course.summary) {
        val label=if(expanded) tr("সংক্ষিপ্ত করুন","Collapse description") else if(short.isEmpty()) tr("বর্ণনা দেখুন","Show description") else tr("বর্ণনা খুলুন","Expand description")
        val state=if(expanded) tr("বিস্তৃত","Expanded") else tr("সংক্ষিপ্ত","Collapsed")
        TextButton(onClick=onToggle,modifier=Modifier.heightIn(min=48.dp).testTag("card-summary-toggle-"+key)
            .semantics { contentDescription=label+": "+course.title; stateDescription=state }) {
            Label(label,14,color=Pine)
        }
    }
    if(text.isNotEmpty()) Label(text,14,color=Ink,modifier=Modifier.testTag("card-summary-"+key))
}
