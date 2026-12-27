package dev.mh.seerahpori

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun ScholarshipApplicationGuidePage(choice:ScholarshipGuideChoice,back:()->Unit,
    read:(ScholarshipGuideChoice)->ScholarshipGuide={ScholarshipApplications.load(it)}) {
    var refresh by remember(choice) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            val description=tr("স্কলারশিপের তালিকায় ফিরুন","Back to scholarships")
            IconButton(back,Modifier.testTag("sch-apply-back").semantics { contentDescription=description }) { Mark(Glyph.BACK,Pine) }
            Label(tr("আবেদনের প্রস্তুতি","Before you apply"),21,FontWeight.Bold,modifier=Modifier.weight(1f))
            IconAction(Glyph.REFRESH,tr("তথ্য হালনাগাদ করুন","Refresh guide")) { refresh++ }
        }
        key(choice,refresh) {
            Online(choice.url,{}, { read(choice).also { require(it.choice==choice) } }) { guide ->
                ApplicationChecklist(guide)
            }
        }
    }
}

@Composable
private fun ApplicationChecklist(guide:ScholarshipGuide) {
    // These are local disclosure switches, not a draft. Never ask for or store contact details.
    var same by remember(guide) { mutableStateOf(false) }
    var expanded by remember(guide) { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().testTag("sch-apply-body"),contentPadding=PaddingValues(18.dp,12.dp,18.dp,24.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item {
            SummaryCard(tr("যে কোর্সের জন্য আবেদন","Selected course")) {
                Label(guide.choice.title,18,FontWeight.Bold,modifier=Modifier.testTag("sch-apply-course"))
                Label(guide.choice.seats,15)
                Label(tr("এখানে শুধু আবেদনের প্রস্তুতি দেখবেন। নাম বা নম্বর দিতে হবে না। কোনো আবেদন পাঠানো হয় না।",
                    "This is a preparation guide. You won’t be asked for a name or number, and no application is sent."),14,color=Muted)
            }
        }
        item {
            SummaryCard(tr("আবেদনের ধাপ","Application stages")) {
                guide.steps.forEachIndexed { i,s ->
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Label((i+1).toString()+".",15,color=Muted);Label(s,15,modifier=Modifier.testTag("sch-apply-step-"+i))
                    }
                }
            }
        }
        item { Label(tr("প্রথম ধাপে যা জানতে চায়","What the first step asks for"),18,FontWeight.Bold) }
        guide.fields.forEachIndexed { i,field ->
            if(i==3) item {
                FilterChip(same,{same=!same},modifier=Modifier.testTag("sch-apply-same-number"),label={ Label(guide.sameLabel) })
            }
            if(i!=3 || !same) item {
                Column { Label(field.label,16,FontWeight.SemiBold,modifier=Modifier.testTag("sch-apply-field-"+i))
                    if(field.hint.isNotEmpty()) Label(field.hint,14,color=Muted) }
            }
        }
        item {
            TextButton({expanded=!expanded},modifier=Modifier.testTag("sch-apply-districts")) {
                Label(if(expanded) tr("জেলার তালিকা বন্ধ করুন","Hide district list") else tr("জেলার তালিকা দেখুন","View district list"))
            }
        }
        if(expanded) itemsIndexed(guide.districts) { i,name -> Label(name,15,modifier=Modifier.testTag("sch-apply-district-"+i)) }
        item {
            SummaryCard(tr("অনুমোদন পেলে কী হবে","If your application is approved")) {
                Label(guide.award,15,modifier=Modifier.testTag("sch-apply-award"))
            }
        }
    }
}
