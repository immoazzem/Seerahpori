package dev.mh.seerahpori

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.graphics.Color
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
    loadPractice:(String)->PracticeInfo={ PublicServices.practice(PublicServices.fetch(it)) },
    courseRefundSource:(()->PolicyTab?)?=null) {
    if(!PublicServices.allowed(route)) return
    if(route!=Site.QUIZ) {
        key(route) { LinkedPolicyReader(route,close,openOfficial,loadPolicy,courseRefundSource) }
        return
    }
    var refresh by remember(route) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().testTag("public-services")) {
        ServicesBar(tr("অনুশীলন","Practice"),close) { refresh++ }
        OfficialPage { openOfficial(route) }
        key(route,refresh) {
            Online(route,{},loadPractice) { info -> PracticePreview(info) }
        }
    }
}

@Composable
private fun ServicesBar(title:String,back:()->Unit,refresh:()->Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
        IconAction(Glyph.BACK,tr("ফিরুন","Back"),onClick=back)
        Label(title,23,FontWeight.Bold,modifier=Modifier.weight(1f))
        IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh"),onClick=refresh)
    }
}

@Composable
private fun OfficialPage(open:()->Unit) {
    Action(tr("অফিসিয়াল পৃষ্ঠা খুলুন ↗","Open official page ↗"),
        Modifier.fillMaxWidth().padding(horizontal=18.dp).testTag("public-services-official"),onClick=open)
}

/** Persist route/label and two scroll integers per visit, never a stale policy body or a URL to launch. */
private fun policySaver(root:String)=listSaver<List<PolicyVisit>,Any>(
    save={ visits -> visits.flatMap { listOf(PolicyNavigation.documents.indexOf(it.tab.url),it.tab.label,it.item,it.offset) } },
    restore={ data ->
        val saved=if(data.size in 4..(PolicyNavigation.maxVisits*4) && data.size%4==0) data.chunked(4).mapNotNull { row ->
            val route=(row[0] as? Int)?.let { PolicyNavigation.documents.getOrNull(it) }
            val label=(row[1] as? String)?.takeIf { it.length<=120 }
            val item=(row[2] as? Int)?.takeIf { it>=0 }
            val offset=(row[3] as? Int)?.takeIf { it>=0 }
            if(route!=null && label!=null && item!=null && offset!=null) PolicyVisit(PolicyTab(route,label),item,offset) else null
        } else emptyList()
        saved.takeIf { it.size*4==data.size && it.firstOrNull()?.tab==PolicyTab(root,"") &&
            it.drop(1).all { visit -> visit.tab.label.isNotBlank() } }
    }
)

@Composable
private fun LinkedPolicyReader(root:String,close:()->Unit,openOfficial:(String)->Unit,load:(String)->PublicPolicy,
    courseRefundSource:(()->PolicyTab?)?) {
    var visits by rememberSaveable(stateSaver=remember(root) { policySaver(root) }) {
        mutableStateOf(listOf(PolicyVisit(PolicyTab(root,""))))
    }
    val linked=visits.size>1
    val up:()->Unit={ if(linked) visits=visits.dropLast(1) else close() }
    BackHandler(enabled=linked,onBack=up)
    val visit=visits.last()
    val url=visit.tab.url
    key(visits.size,url) {
        val scroll=rememberLazyListState(visit.item,visit.offset)
        var refresh by remember { mutableIntStateOf(0) }
        Column(Modifier.fillMaxSize().testTag("public-services")) {
            ServicesBar(tr("নীতি","Policies"),up) { refresh++ }
            // Settings explicitly selected the root. A linked official handoff appears only after validation.
            if(!linked && courseRefundSource==null) OfficialPage { openOfficial(root) }
            key(refresh) {
                val path=visits
                Online(url,{}, {
                    if(courseRefundSource==null) PolicyNavigation.read(path,load)
                    else {
                        val link=courseRefundSource()
                        if(link==null || root!=Site.REFUND || link.url!=root) PolicyReading(null)
                        else PolicyNavigation.read(path,load,link)
                    }
                }) { result ->
                    val policy=result.document
                    if(policy==null) {
                        Label(tr("নীতির লিংকটি এখন যাচাই করা যাচ্ছে না। ফিরে যান অথবা হালনাগাদ করুন।",
                            "This policy link could not be verified. Go back or refresh."),15,color=Muted,
                            modifier=Modifier.padding(18.dp).testTag("policy-link-unavailable"))
                    } else {
                        if(linked && courseRefundSource==null) OfficialPage { openOfficial(policy.url) }
                        if(policy.header.tabs.size>1) {
                            Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=4.dp).selectableGroup(),
                                verticalAlignment=Alignment.CenterVertically) {
                                policy.header.tabs.forEach { tab ->
                                    val selected=tab.url==policy.url
                                    Box(Modifier.weight(1f).heightIn(min=48.dp)
                                        .background(if(selected) Soft else Color.Transparent,RoundedCornerShape(12.dp))
                                        .testTag("policy-tab-"+tab.url.substringAfterLast('/'))
                                        .selectable(selected=selected,role=Role.Tab) {
                                            if(!selected) visits=PolicyNavigation.enter(path,tab,scroll.firstVisibleItemIndex,
                                                scroll.firstVisibleItemScrollOffset)
                                        }.padding(horizontal=5.dp,vertical=6.dp),contentAlignment=Alignment.Center) {
                                        Label(tab.label,14,if(selected) FontWeight.Bold else FontWeight.Medium,Pine)
                                    }
                                }
                            }
                        }
                        PolicyPreview(policy,scroll)
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicyPreview(policy:PublicPolicy,scroll:LazyListState) {
    LazyColumn(Modifier.fillMaxSize().testTag("public-policy"),state=scroll,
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
        if(info.publisherFacts.isNotEmpty()) item {
            SummaryCard(tr("কুইজ সম্পর্কে সীরাহ পড়ির তথ্য","About the quiz, from Seerahpori")) {
                info.publisherFacts.forEach { fact -> Label(fact,15) }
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
