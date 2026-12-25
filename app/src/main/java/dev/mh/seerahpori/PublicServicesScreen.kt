package dev.mh.seerahpori

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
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
    // Public labels only. No form data/attempt ID is stored or sent. Ignore a restored
    // selection if the newly fetched option list no longer advertises that label.
    var localLevel by rememberSaveable { mutableStateOf<String?>(null) }
    var localLength by rememberSaveable { mutableStateOf<String?>(null) }
    fun resolve(choice:String?,options:List<PracticeOption>) =
        options.singleOrNull { it.title==choice } ?: options.single { it.defaultSelected }
    val level=resolve(localLevel,info.difficulties)
    val length=resolve(localLength,info.lengths)
    LazyColumn(Modifier.fillMaxSize().testTag("public-practice-preview"),
        contentPadding=PaddingValues(18.dp,12.dp,18.dp,24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            SummaryCard(info.title) {
                Label(info.lead,15)
                Label(tr("এখানে বেছে নিলেও কুইজ শুরু হবে না। অফিসিয়াল পৃষ্ঠায় গেলে আবার বেছে নিতে হবে।",
                    "Choosing here does not start a quiz. Choose again on the official page to continue."),13,color=Muted)
            }
        }
        item {
            PracticeChoices(tr("কঠিনতার মাত্রা","Difficulty"),"difficulty",info.difficulties,level.title) { localLevel=it }
        }
        item {
            PracticeChoices(tr("প্রশ্নের সংখ্যা","Quiz length"),"length",info.lengths,length.title) { localLength=it }
        }
        item {
            SummaryCard(tr("আপনার পছন্দ","Your selection")) {
                Label("${level.title} · ${length.title} ${length.description}",16,FontWeight.SemiBold,
                    modifier=Modifier.testTag("practice-local-summary"))
            }
        }
        item {
            SummaryCard(tr("অ্যাকাউন্ট তথ্য","Account information")) {
                Label(info.warning,15)
            }
        }
    }
}

@Composable
private fun PracticeChoices(label:String,group:String,options:List<PracticeOption>,selectedTitle:String,choose:(String)->Unit) {
    SummaryCard(label) {
        Column(Modifier.selectableGroup()) {
            options.forEachIndexed { index,option ->
                val active=option.title==selectedTitle
                Row(Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("practice-$group-$index")
                    .selectable(selected=active,role=Role.RadioButton) { choose(option.title) }
                    .padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
                    RadioButton(selected=active,onClick=null)
                    Column(Modifier.padding(start=12.dp)) {
                        Label(option.title,16,FontWeight.SemiBold)
                        Label(option.description,13,color=Muted)
                    }
                }
            }
        }
    }
}
