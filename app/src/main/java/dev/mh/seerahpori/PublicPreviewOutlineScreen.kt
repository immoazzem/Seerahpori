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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

private data class OutlineRead(val value:PreviewCourseOutline?)

/** Only explicitly selected and freshly rechecked other free lessons may replace the classroom.
 * This page never owns a decoder or issues a Play command. */
@Composable
internal fun PublicPreviewOutlineScreen(current:String,source:String,select:(String)->Unit,close:()->Unit,
    load:(String)->PublicCourseDetail={PublicCourseDetails.parse(it,PublicCourseDetails.fetch(it))}) {
    if(Student.preview(current)?.url!=source) return
    val scope=rememberCoroutineScope()
    var query by rememberSaveable(current) { mutableStateOf("") }
    var revision by remember(current) { mutableIntStateOf(0) }
    var checking by remember(current) { mutableStateOf(false) }
    var notice by remember(current) { mutableStateOf(false) }
    val keyboard=LocalSoftwareKeyboardController.current
    val focus=LocalFocusManager.current
    Surface(Modifier.fillMaxSize(),color=Backdrop) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal=16.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                IconAction(Glyph.BACK,tr("ক্লাসে ফিরুন","Back to lesson"),onClick=close)
                Label(tr("পুরো পাঠ্যসূচি","Full course outline"),20,FontWeight.Bold,modifier=Modifier.weight(1f))
                if(checking) CircularProgressIndicator(Modifier.size(22.dp),strokeWidth=2.dp)
                else IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh")) { notice=false;revision++ }
            }
            if(notice) Label(tr("ফ্রি ক্লাসটি এখন যাচাই করা যায়নি। কোনো ক্লাস খোলা হয়নি।",
                "Could not verify this free preview. No lesson was opened."),14,color=Muted)
            key(current,revision) {
                Online(source,{}, { url -> OutlineRead(PublicPreviewOutlines.checked(current,url,load(url))) }) { initial ->
                    var latest by remember { mutableStateOf(initial) }
                    val outline=latest.value
                    if(outline==null) {
                        Label(tr("এই ফ্রি ক্লাসটি এখন কোর্সের প্রকাশিত পাঠ্যসূচিতে পাওয়া যায়নি।",
                            "This preview could not be verified in the published outline."),15)
                    } else {
                        Label(outline.courseTitle,17,FontWeight.SemiBold,lines=2)
                        Label(tr(outline.modules.size.bangla()+"টি মডিউল · "+outline.total.bangla()+"টি ক্লাস",
                            outline.modules.size.toString()+" modules · "+outline.total+" classes"),14,color=Muted)
                        OutlinedTextField(query,{query=it.take(160)},Modifier.fillMaxWidth().testTag("preview-outline-search"),
                            singleLine=true,label={Label(tr("ক্লাসের নাম, নম্বর বা মডিউল","Class name, number or module"),14)},
                            keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
                            keyboardActions=KeyboardActions(onSearch={focus.clearFocus();keyboard?.hide()}))
                        val homeworkCount=remember(outline) { outline.modules.sumOf { m -> m.lessons.count { it.advertisesHomework } } }
                        var markedOnly by rememberSaveable(current,homeworkCount>0) { mutableStateOf(false) }
                        val onlyMarked=markedOnly && homeworkCount>0
                        HomeworkFilterChip(homeworkCount,onlyMarked) { markedOnly=!onlyMarked }
                        val modules=remember(outline,query,onlyMarked) {
                            outline.search(query).mapNotNull { it.withHomeworkFilter(onlyMarked) }
                        }
                        val list=rememberLazyListState()
                        LaunchedEffect(query,onlyMarked){list.scrollToItem(0)}
                        if(modules.isEmpty()) Label(tr("কোনো ক্লাস পাওয়া যায়নি","No matching classes"),15,color=Muted)
                        LazyColumn(Modifier.fillMaxWidth().weight(1f).testTag("preview-outline-rows"),state=list,
                            contentPadding=PaddingValues(vertical=12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                            modules.forEach { module ->
                                item { Label(module.title,16,FontWeight.Bold,Pine,Modifier.padding(top=8.dp)) }
                                items(module.lessons) { row ->
                                    val target=row.preview
                                    val allowed=target!=null && row.free && outline.canOpen(target)
                                    Column(Modifier.fillMaxWidth().then(if(allowed || row.preview==current) Modifier
                                        else Modifier.testTag("outline-reference")).padding(vertical=4.dp)) {
                                        if(row.number.isNotBlank()) Label(row.number,12,color=Muted)
                                        Label(row.title,15,FontWeight.Medium)
                                        PublicHomeworkLabel(row)
                                        if(allowed) TextButton(enabled=!checking,
                                            modifier=Modifier.testTag("outline-play:"+target),onClick={
                                                if(checking) return@TextButton
                                                checking=true;notice=false;focus.clearFocus();keyboard?.hide()
                                                scope.launch {
                                                    try {
                                                        val fresh=withContext(Dispatchers.IO) {
                                                            OutlineRead(PublicPreviewOutlines.checked(current,source,load(source)))
                                                        }
                                                        latest=fresh
                                                        if(fresh.value?.canOpen(target)==true) select(target)
                                                        else notice=true
                                                    } catch(e:CancellationException) { throw e }
                                                    catch(_:Exception) { notice=true }
                                                    finally { checking=false }
                                                }
                                            }) { Label(tr("এই ফ্রি ক্লাস খুলুন","Open free lesson"),14,color=Pine) }
                                        else Label(if(row.free && target==current) tr("বর্তমান ফ্রি ক্লাস","Current free lesson")
                                            else tr("শুধু পাঠ্যসূচি","Outline only"),12,color=Muted)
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
}
