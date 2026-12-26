package dev.mh.seerahpori

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

private data class CampaignOutline(val title:String,val modules:List<PublicModule>)

/** Two anonymous public reads; a failed corroborating read does not hide the text of the campaign. */
private fun readOutline(campaign:()->CampaignInfo,detail:(String)->PublicCourseDetail):CampaignOutline {
    val info=campaign()
    val course=info.preview?.let(Student::preview)?.takeIf { it.slug=="quran-shikhi" && info.curriculum.isNotEmpty() }
    val official=course?.let {
        try { detail(it.url) } catch(e:CancellationException) { throw e } catch(_:Exception) { null }
    }
    return CampaignOutline(info.title,CampaignCurriculum.merge(info.curriculum,info.preview,official))
}

@Composable
internal fun CampaignCurriculumScreen(campaign:()->CampaignInfo,detail:(String)->PublicCourseDetail,
    open:(String)->Unit,close:()->Unit) {
    var revision by remember { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    val keyboard=LocalSoftwareKeyboardController.current
    val focus=LocalFocusManager.current
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal=16.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            val desc=tr("ক্যাম্পেইনে ফিরুন","Back to campaign")
            IconButton(close,Modifier.testTag("campaign-curriculum-back").semantics { contentDescription=desc }) { Mark(Glyph.BACK,Pine) }
            Label(tr("কোর্সের পাঠ্যসূচি","Course curriculum"),21,FontWeight.Bold,modifier=Modifier.weight(1f))
            IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh")) { revision++ }
        }
        key(revision) {
            Online(PublicCampaign.URL,{}, { readOutline(campaign,detail) }) { initial ->
                val scope=rememberCoroutineScope()
                var current by remember { mutableStateOf(initial) }
                var checking by remember { mutableStateOf(false) }
                var changed by remember { mutableStateOf(false) }
                if(changed) Label(tr("ফ্রি ক্লাসটি যাচাই করা যায়নি। কোনো ক্লাস খোলা হয়নি।",
                    "Could not verify this free lesson. No class was opened."),14,color=Muted,modifier=Modifier.testTag("campaign-curriculum-changed"))
                if(current.modules.isEmpty()) {
                    Label(tr("ক্যাম্পেইনের পাঠ্যসূচি এখন পাওয়া যাচ্ছে না।","The campaign outline is unavailable."),15)
                } else {
                    Label(current.title,16,FontWeight.SemiBold,lines=2)
                    val modules=current.modules
                    val n=modules.size;val all=modules.sumOf { it.lessons.size };val free=modules.sumOf { m->m.lessons.count { it.free } }
                    Label(tr(n.bangla()+"টি মডিউল · "+all.bangla()+"টি ক্লাস তালিকায় · "+free.bangla()+"টি ফ্রি চিহ্নিত",
                        "$n modules · $all listed classes · $free marked free"),14,color=Muted,modifier=Modifier.testTag("campaign-curriculum-count"))
                    OutlinedTextField(query,{query=it.take(160)},Modifier.fillMaxWidth().testTag("campaign-curriculum-search"),
                        singleLine=true,label={Label(tr("ক্লাসের নাম, নম্বর বা মডিউল","Class name, number or module"),14)},
                        keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
                        keyboardActions=KeyboardActions(onSearch={focus.clearFocus();keyboard?.hide()}))
                    val shown=remember(modules,query){modules.searchPublicLessons(query)}
                    val list=rememberLazyListState()
                    LaunchedEffect(query){list.scrollToItem(0)}
                    if(shown.isEmpty()) Label(tr("কোনো ক্লাস পাওয়া যায়নি","No matching classes"),15,color=Muted)
                    LazyColumn(Modifier.fillMaxWidth().weight(1f).testTag("campaign-curriculum-rows"),state=list,
                        contentPadding=PaddingValues(vertical=10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        shown.forEach { module ->
                            item { Label(module.title,16,FontWeight.Bold,Pine,Modifier.padding(top=6.dp)) }
                            items(module.lessons) { row ->
                                Column(Modifier.fillMaxWidth().padding(vertical=3.dp)) {
                                    Label(row.number,12,color=Muted)
                                    Label(row.title,15,FontWeight.Medium)
                                    val target=row.preview
                                    if(target==null) Label(if(row.free) tr("ফ্রি চিহ্নিত · লিংক যাচাই হয়নি","Marked free · link not verified")
                                        else tr("শুধু পাঠ্যসূচি","Outline only"),12,color=Muted)
                                    else TextButton(enabled=!checking,modifier=Modifier.testTag("campaign-curriculum-play:"+target),onClick={
                                        if(checking) return@TextButton
                                        checking=true;changed=false;focus.clearFocus();keyboard?.hide()
                                        scope.launch {
                                            try {
                                                val next=withContext(Dispatchers.IO) { readOutline(campaign,detail) }
                                                current=next
                                                val same=next.modules.filter { it.title==module.title }
                                                    .sumOf { m->m.lessons.count { it==row && it.free && it.preview==target } }==1
                                                if(same) open(target) else changed=true
                                            } catch(e:CancellationException) { throw e }
                                            catch(_:Exception) { current=CampaignOutline("",emptyList());changed=true }
                                            finally { checking=false }
                                        }
                                    }) { Label(tr("ফ্রি ক্লাস খুলুন","Open free lesson"),14,color=Pine) }
                                }
                                HorizontalDivider(color=Line)
                            }
                        }
                    }
                }
            }
        }
    }
}
