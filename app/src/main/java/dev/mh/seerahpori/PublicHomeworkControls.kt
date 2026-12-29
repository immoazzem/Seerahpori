package dev.mh.seerahpori

import androidx.compose.material3.FilterChip
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

@Composable
internal fun HomeworkFilterChip(count:Int,selected:Boolean,onSelect:()->Unit) {
    if(count>0) FilterChip(selected=selected,onClick=onSelect,modifier=Modifier.testTag("public-homework-filter"),
        label={ Label(tr("হোমওয়ার্ক চিহ্নিত ক্লাস ("+count.bangla()+")","Homework-marked classes ("+count+")"),14) })
}

@Composable
internal fun PublicHomeworkLabel(row:PublicLesson) {
    if(row.advertisesHomework) Label(tr("হোমওয়ার্ক","Homework"),12,color=Pine,
        modifier=Modifier.testTag("public-homework-label:"+row.number))
}
