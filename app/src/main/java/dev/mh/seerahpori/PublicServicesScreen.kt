package dev.mh.seerahpori

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun PublicServicesPage(route:String,close:()->Unit,openOfficial:(String)->Unit,
    loadPolicy:(String)->PublicPolicy={ PublicServices.policy(it,PublicServices.fetch(it)) },
    loadPractice:(String)->PracticeInfo={ PublicServices.practice(PublicServices.fetch(it)) }) {
    var refresh by remember(route) { mutableIntStateOf(0) }
    if(!PublicServices.allowed(route)) return
    Column(Modifier.fillMaxSize().testTag("public-services")) {
        Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
            IconAction(Glyph.BACK,tr("ফিরুন","Back"),onClick=close)
            Label(if(route==Site.QUIZ) tr("অনুশীলন","Practice") else tr("নীতি","Policies"),
                23,FontWeight.Bold,modifier=Modifier.weight(1f))
            IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh")) { refresh++ }
        }
        // Keep the official fallback available even if the public parser fails.
        Action(tr("অফিসিয়াল পৃষ্ঠা খুলুন ↗","Open official page ↗"),
            Modifier.fillMaxWidth().padding(horizontal=18.dp).testTag("public-services-official"),
            onClick={ openOfficial(route) })
        key(route,refresh) {
            if(route==Site.QUIZ) Online(route,{},loadPractice) { info -> PracticePreview(info) }
            else Online(route,{},loadPolicy) { info ->
                if(info.url==route) PolicyPreview(info)
            }
        }
    }
}

@Composable
private fun PolicyPreview(policy:PublicPolicy) {
    LazyColumn(Modifier.fillMaxSize().testTag("public-policy"),
        contentPadding=PaddingValues(18.dp,12.dp,18.dp,24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            SummaryCard(policy.title) {
                SelectionContainer {
                    Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Label(policy.lead,15)
                        Label(policy.updated,13,color=Muted)
                    }
                }
                Label(tr("বর্তমান অফিসিয়াল নীতি পড়ুন। এখানে কোনো অনুরোধ পাঠানো হয় না।",
                    "Read the current official policy. No requests are submitted here."),13,color=Muted)
            }
        }
        items(policy.sections) { section ->
            SummaryCard(section.title) {
                SelectionContainer {
                    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        section.lines.forEach { line -> Label(line,15) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PracticePreview(info:PracticeInfo) {
    LazyColumn(Modifier.fillMaxSize().testTag("public-practice-preview"),
        contentPadding=PaddingValues(18.dp,12.dp,18.dp,24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            SummaryCard(info.title) {
                Label(info.lead,15)
                Label(tr("এটি শুধু বিকল্পের পূর্বরূপ। কুইজ শুরু করতে অফিসিয়াল পৃষ্ঠা খুলুন।",
                    "This is a preview of the available options. Open the official page to set up and start a quiz."),13,color=Muted)
            }
        }
        item {
            SummaryCard(tr("কঠিনতার মাত্রা","Difficulty")) {
                info.difficulties.forEach { option ->
                    Label(option.title,16,FontWeight.SemiBold)
                    Label(option.description,13,color=Muted)
                }
            }
        }
        item {
            SummaryCard(tr("প্রশ্নের সংখ্যা","Quiz length")) {
                info.lengths.forEach { option ->
                    Label(option.title,16,FontWeight.SemiBold)
                    Label(option.description,13,color=Muted)
                }
            }
        }
        item {
            SummaryCard(tr("অ্যাকাউন্ট তথ্য","Account information")) {
                Label(info.warning,15)
            }
        }
    }
}
