package dev.mh.seerahpori

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Guest reading only. Intentionally has no navigation, URL or checkout callback. */
@Composable
internal fun CampaignGuideScreen(
    load:()->CampaignInfo,
    readInstructor:(CampaignInstructorKey)->List<String>? = PublicCampaign::fetchInstructor,
    close:()->Unit,
) {
    var revision by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
            IconAction(Glyph.BACK,tr("ক্যাম্পেইনে ফিরুন","Back to campaign"),onClick=close)
            Label(tr("কোর্স পরিচিতি ও প্রশ্নোত্তর","Course guide and FAQs"),20,FontWeight.Bold,modifier=Modifier.weight(1f))
            IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh")) { revision++ }
        }
        key(revision) {
            Online(PublicCampaign.URL,{}, {load()}) { current->
                if(current.guide.empty) SummaryCard(tr("এই ক্যাম্পেইনের কোর্স পরিচিতি এখন পাওয়া যাচ্ছে না।","The campaign guide is no longer available."),
                    modifier=Modifier.padding(16.dp).testTag("campaign-guide-unavailable"))
                else GuideEditorial(current.guide,readInstructor)
            }
        }
    }
}

@Composable
private fun GuideHeading(title:String) {
    Label(title,19,FontWeight.Bold,Pine,modifier=Modifier.semantics { heading() })
}

private sealed interface ProfileRead {
    class Pending:ProfileRead
    data class Open(val paragraphs:List<String>):ProfileRead
    object Withdrawn:ProfileRead
    object Failed:ProfileRead
}

@Composable
private fun GuideEditorial(guide:CampaignGuide,readInstructor:(CampaignInstructorKey)->List<String>?) {
    // Keep independent disclosure state across off-screen rows, not across changed publications.
    val states=remember(guide) { mutableStateMapOf<String,Boolean>() }
    val profiles=remember(guide) { mutableStateMapOf<CampaignInstructorKey,ProfileRead>() }
    val scope=rememberCoroutineScope()
    val position=rememberLazyListState()
    fun toggle(identity:CampaignInstructorKey) {
        val previous=profiles[identity]
        fun visibleIndex()=position.layoutInfo.visibleItemsInfo.firstOrNull { it.key=="instructor:"+identity.name }?.index
        when(previous) {
            is ProfileRead.Open -> {
                val oldButton=visibleIndex()
                profiles.remove(identity)
                if(oldButton!=null) position.requestScrollToItem((oldButton-previous.paragraphs.size).coerceAtLeast(0))
            }
            is ProfileRead.Pending,ProfileRead.Withdrawn -> return
            else -> {
                val request=ProfileRead.Pending()
                profiles[identity]=request
                scope.launch {
                    val result=try {
                        withContext(Dispatchers.IO){readInstructor(identity)}?.let { ProfileRead.Open(it) } ?: ProfileRead.Withdrawn
                    } catch(e:CancellationException) { throw e }
                    catch(_:Exception) { ProfileRead.Failed }
                    if(profiles[identity]===request) {
                        val oldButton=visibleIndex()
                        profiles[identity]=result
                        // Text expands above the toggle, just as on the publisher's card. Keep
                        // the start readable, but don't jump a learner who scrolled elsewhere.
                        if(result is ProfileRead.Open && oldButton!=null) position.requestScrollToItem(oldButton)
                    }
                }
            }
        }
    }
    LazyColumn(Modifier.fillMaxSize().testTag("campaign-guide-list"),state=position,contentPadding=PaddingValues(18.dp,8.dp,18.dp,24.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        guide.sections.forEachIndexed { i,section->
            item(key="heading:$i") { GuideHeading(section.title) }
            section.rows.forEachIndexed { j,row->
                item(key="text:$i:$j") {
                    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                        if(row.label.isNotEmpty()) Label(row.label,16,FontWeight.SemiBold)
                        if(row.text.isNotEmpty()) Label(row.text,15)
                    }
                }
                row.instructor?.let { identity->
                    val status=profiles[identity]
                    if(status is ProfileRead.Open) itemsIndexed(status.paragraphs,key={ n,_->"bio:"+identity.name+":"+n }) { _,paragraph->
                        Label(paragraph,15,modifier=Modifier.fillMaxWidth())
                    }
                    item(key="instructor:"+identity.name) { InstructorToggle(identity,status){toggle(identity)} }
                }
            }
            item(key="end:$i") { HorizontalDivider(color=Line) }
        }
        if(guide.questions.isNotEmpty()) {
            item(key="faq-head") { GuideHeading(guide.faqHeading) }
            items(guide.questions,key={"q:"+it.question}) { row->
                val expanded=states[row.question] ?: row.initiallyOpen
                val description=if(expanded) tr("খোলা","Expanded") else tr("বন্ধ","Collapsed")
                Column(Modifier.fillMaxWidth()) {
                    TextButton(onClick={states[row.question]=!expanded},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)
                        .testTag("guide-q:"+row.question).semantics {
                            stateDescription=description
                            if(expanded) collapse { states[row.question]=false;true } else expand { states[row.question]=true;true }
                        },contentPadding=PaddingValues(horizontal=4.dp,vertical=8.dp)) {
                        Label(row.question,16,FontWeight.SemiBold,modifier=Modifier.weight(1f))
                        Box(Modifier.padding(start=6.dp).rotate(if(expanded) -90f else 90f)) { Mark(Glyph.NEXT,Pine,17) }
                    }
                    if(expanded) Label(row.answer,15,modifier=Modifier.padding(start=4.dp,end=4.dp,bottom=10.dp))
                    HorizontalDivider(color=Line)
                }
            }
        }
    }
}

@Composable
private fun InstructorToggle(identity:CampaignInstructorKey,status:ProfileRead?,toggle:()->Unit) {
    val name=identity.name
    if(status==ProfileRead.Withdrawn) {
        Label(tr("প্রশিক্ষকের বিস্তারিত পরিচিতি এখন আর পাওয়া যাচ্ছে না।","The full instructor profile is no longer available."),14,
            modifier=Modifier.testTag("guide-instructor-unavailable:"+name))
        return
    }
    val open=status is ProfileRead.Open
    val pending=status is ProfileRead.Pending
    val description=when { pending->tr("যাচাই হচ্ছে","Checking");open->tr("খোলা","Expanded");else->tr("বন্ধ","Collapsed") }
    Column(Modifier.fillMaxWidth()) {
        if(status==ProfileRead.Failed) Label(tr("পরিচিতি যাচাই করা যায়নি। আবার চেষ্টা করুন।","Couldn’t verify the instructor profile. Try again."),14)
        if(pending) Label(tr("প্রকাশিত পরিচিতি যাচাই হচ্ছে…","Checking the published profile…"),14)
        TextButton(onClick=toggle,enabled=!pending,modifier=Modifier.heightIn(min=48.dp).testTag("guide-instructor:"+name).semantics {
            stateDescription=description
            if(!pending) { if(open) collapse { toggle();true } else expand { toggle();true } }
        }) {
            Label(if(open) CampaignInstructorPanel.LESS else CampaignInstructorPanel.MORE,16,FontWeight.SemiBold,Pine)
            Box(Modifier.padding(start=6.dp).rotate(if(open) -90f else 90f)) { Mark(Glyph.NEXT,Pine,17) }
        }
    }
}
