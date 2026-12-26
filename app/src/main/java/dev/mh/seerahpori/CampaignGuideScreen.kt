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

/** Guest reading only. Intentionally has no navigation, URL or checkout callback. */
@Composable
internal fun CampaignGuideScreen(load:()->CampaignInfo,close:()->Unit) {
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
                else GuideEditorial(current.guide)
            }
        }
    }
}

@Composable
private fun GuideHeading(title:String) {
    Label(title,19,FontWeight.Bold,Pine,modifier=Modifier.semantics { heading() })
}

@Composable
private fun GuideEditorial(guide:CampaignGuide) {
    // Keep independent disclosure state across off-screen rows, not across changed publications.
    val states=remember(guide) { mutableStateMapOf<String,Boolean>() }
    LazyColumn(Modifier.fillMaxSize().testTag("campaign-guide-list"),contentPadding=PaddingValues(18.dp,8.dp,18.dp,24.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        guide.sections.forEachIndexed { i,section->
            item(key="heading:$i") { GuideHeading(section.title) }
            itemsIndexed(section.rows,key={j,_->"text:$i:$j"}) { _,row->
                Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                    if(row.label.isNotEmpty()) Label(row.label,16,FontWeight.SemiBold)
                    if(row.text.isNotEmpty()) Label(row.text,15)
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
