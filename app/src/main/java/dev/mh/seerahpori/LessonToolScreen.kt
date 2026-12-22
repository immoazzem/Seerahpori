package dev.mh.seerahpori

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import kotlinx.coroutines.*

@Composable
private fun LessonTool.title()=when(this) {
    LessonTool.Notes -> tr("অ্যাকাউন্ট নোট","Account notes")
    LessonTool.Homework -> tr("হোমওয়ার্ক","Homework")
    LessonTool.Ask -> tr("শিক্ষককে প্রশ্ন","Ask teacher")
    LessonTool.Quiz -> tr("কুইজ","Quiz")
}

@Composable
internal fun ToolStrip(tools:List<LessonTool>,open:(LessonTool)->Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("lesson-tools"),
        horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        tools.forEach { tool ->
            val icon=when(tool) {
                LessonTool.Notes -> Glyph.LOCK
                LessonTool.Homework -> Glyph.EDIT
                LessonTool.Quiz -> Glyph.QUIZ
                LessonTool.Ask -> Glyph.GO
            }
            AssistChip(onClick={open(tool)},modifier=Modifier.testTag("tool-"+tool.id),
                leadingIcon={Mark(icon,Pine,16)},
                label={Label(tool.title(),14,FontWeight.SemiBold,Pine)})
        }
    }
}

@Composable
internal fun LessonToolDialog(link:String,name:String,tool:LessonTool,signIn:()->Unit,close:()->Unit) {
    val context=LocalContext.current
    var epoch by remember { mutableIntStateOf(0) }
    key(epoch) {
        val session=remember { runCatching { ToolSession(context,link,tool) }.getOrNull() }
        DisposableEffect(session) { onDispose { session?.close() } }
        var initial by remember { mutableStateOf<ToolSnapshot?>(null) }
        var loading by remember { mutableStateOf(true) }
        var expired by remember { mutableStateOf(false) }
        LaunchedEffect(session) {
            try { initial=session?.read() }
            catch(e:CancellationException) { throw e }
            catch(_:SignInNeeded) { expired=true }
            catch(_:Exception) { /* Show the retry button. */ }
            finally { loading=false }
        }
        val data=initial
        if(data!=null && session!=null) {
            ToolContent(name,tool,data,{epoch++},close,{close();signIn()},session::perform)
        } else {
            Dialog(onDismissRequest=close,properties=DialogProperties(securePolicy=SecureFlagPolicy.SecureOn)) {
                Surface(shape=RoundedCornerShape(24.dp),color=Paper) {
                    Column(Modifier.fillMaxWidth().padding(22.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Label(tool.title(),19,FontWeight.Bold)
                        if(loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                        else {
                            Label(if(expired) tr("আবার লগইন করুন","Please sign in again")
                                else tr("এই ক্লাসের তথ্য লোড করা যায়নি।","Couldn’t load this lesson’s information."))
                            Button(onClick={if(expired) {close();signIn()} else epoch++}) {
                                Text(if(expired) tr("লগইন","Sign in") else tr("আবার চেষ্টা করুন","Retry"))
                            }
                        }
                        TextButton(onClick=close) { Text(tr("ফিরুন","Back")) }
                    }
                }
            }
        }
    }
}

@Composable
private fun actionLabel(tool:LessonTool)=when(tool) {
    LessonTool.Notes -> tr("নোট সংরক্ষণ করুন","Save note")
    LessonTool.Homework -> tr("হোমওয়ার্ক জমা দিন","Submit homework")
    LessonTool.Ask -> tr("প্রশ্ন পাঠান","Send question")
    LessonTool.Quiz -> tr("কুইজ জমা দিন","Submit quiz")
}

@Composable
internal fun ToolContent(name:String,tool:LessonTool,initial:ToolSnapshot,refresh:()->Unit,
                         close:()->Unit,signIn:()->Unit,
                         perform:suspend (String,ToolSnapshot,Answer,Int)->ToolSnapshot) {
    var data by remember { mutableStateOf(initial) }
    var answer by remember { mutableStateOf(Answer()) }
    var busy by remember { mutableStateOf(false) }
    var changed by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf("") }
    var uncertain by remember { mutableStateOf(false) }
    var expired by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    val scroll=rememberScrollState()
    fun navigate(action:String) {
        when(action) {
            "close" -> close()
            "refresh" -> refresh()
            "login" -> signIn()
        }
    }
    fun leave(action:String) {
        if(busy) return
        if(changed || answer!=Answer()) pending=action else navigate(action)
    }
    fun send(op:String,index:Int) {
        if(busy || uncertain || expired) return
        busy=true
        sent=false
        scope.launch {
            try {
                val updated=perform(op,data,answer,index)
                if(op=="submit") {
                    if(updated.acknowledges(tool,data,answer)) {
                        sent=true
                        answer=Answer()
                        changed=false
                    } else uncertain=true
                } else if(op=="select") changed=true
                data=updated
            } catch(e:CancellationException) { throw e }
            catch(_:SignInNeeded) { expired=true }
            catch(_:Exception) { uncertain=true }
            finally { busy=false }
            if(op!="select" || expired || uncertain) scroll.scrollTo(0)
        }
    }
    Dialog(onDismissRequest={leave("close")},properties=DialogProperties(
        usePlatformDefaultWidth=false,securePolicy=SecureFlagPolicy.SecureOn)) {
        Column(Modifier.fillMaxSize().background(Backdrop).safeDrawingPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().background(Paper).padding(5.dp),verticalAlignment=Alignment.CenterVertically) {
                IconAction(Glyph.BACK,tr("ফিরুন","Back")) {leave("close")}
                Column(Modifier.weight(1f)) {
                    Label(tool.title(),18,FontWeight.Bold)
                    Label(name,13,color=Muted,lines=1)
                }
                if(busy) CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp),strokeWidth=2.dp)
                else IconAction(Glyph.REFRESH,tr("আবার লোড করুন","Refresh")) {leave("refresh")}
            }
            val enabled=!busy && !uncertain && !expired
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)
                .padding(horizontal=18.dp,vertical=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                if(expired || uncertain) {
                    Label(if(expired) tr("লগইনের মেয়াদ শেষ হয়েছে।","Your session has expired.")
                        else tr("পরিবর্তন নিশ্চিত হয়নি। আবার পাঠানোর আগে তথ্য রিফ্রেশ করে দেখুন।",
                            "Couldn’t confirm the change. Refresh and check before sending again."),
                        15,FontWeight.SemiBold,MaterialTheme.colorScheme.error,Modifier.testTag("check-result"))
                    Button(onClick={leave(if(expired) "login" else "refresh")}) {
                        Text(if(expired) tr("লগইন","Sign in") else tr("আবার লোড করুন","Refresh"))
                    }
                }
                if(data.error.isNotEmpty()) Label(data.error,color=MaterialTheme.colorScheme.error)
                if(sent) Label(tr("ক্লাসে পরিবর্তন দেখা যাচ্ছে।","Your change appears in the classroom."),
                    15,FontWeight.SemiBold,Pine,Modifier.testTag("receipt"))
                if(data.status.isNotBlank()) Label(data.status,14,FontWeight.Medium,Muted)
                if(data.task.isNotBlank()) ToolCard(data.task)
                if(data.result.isNotBlank()) ToolCard(data.result)
                if(tool==LessonTool.Quiz) {
                    key(data.at) { QuizSteps(data,enabled) { op,index ->
                        if(op=="submit" || op=="restart") pending=op else send(op,index)
                    } }
                } else {
                    if(data.canWrite) AnswerEditor(tool,data,answer,enabled,{answer=it;sent=false},{pending="submit"})
                    if(data.entries.isEmpty() && data.empty.isNotBlank()) Label(data.empty,14,color=Muted)
                    data.entries.forEach { ToolCard(it) }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
        if(pending.isNotEmpty()) {
            val action=pending
            val title=when(action) {
                "submit" -> actionLabel(tool)
                "restart" -> tr("কুইজ আবার শুরু করুন","Retake quiz")
                else -> tr("খসড়া মুছুন","Discard changes")
            }
            val explanation=when(action) {
                "submit" -> when(tool) {
                    LessonTool.Notes -> tr("নোটটি সীরাহপড়ি অ্যাকাউন্টে রাখা হবে।","Save this private note to your Seerahpori account?")
                    LessonTool.Ask -> tr("এই প্রশ্নটি শিক্ষককে পাঠাবেন?","Send this question to the teacher?")
                    LessonTool.Homework -> tr("এই ক্লাসে আপনার উত্তর ও সংযুক্তি জমা দেবেন?","Submit this work and any attachment for this lesson?")
                    LessonTool.Quiz -> tr("নম্বরের জন্য উত্তরগুলো জমা দেবেন?","Submit your answers for grading?")
                }
                "restart" -> tr("নতুন করে কুইজ শুরু করবেন?","Start a new attempt?")
                else -> tr("এখানে লেখা বা বেছে নেওয়া উত্তর হারাতে পারেন।","You may lose your draft or selected answers.")
            }
            AlertDialog(onDismissRequest={pending=""},title={Label(title,19,FontWeight.Bold)},
                text={Label(explanation)},confirmButton={
                    TextButton(onClick={
                        pending=""
                        if(action=="submit" || action=="restart") send(action,-1) else navigate(action)
                    },modifier=Modifier.testTag("confirm-action")) {Text(title)}
                },dismissButton={
                    TextButton(onClick={pending=""},modifier=Modifier.testTag("cancel-action")) {Text(tr("বাতিল","Cancel"))}
                })
        }
    }
}

@Composable
private fun ToolCard(text:String) {
    Surface(Modifier.fillMaxWidth(),color=Paper,shape=RoundedCornerShape(16.dp)) {
        SelectionContainer { Label(text,16,modifier=Modifier.padding(16.dp)) }
    }
}

@Composable
private fun AnswerEditor(tool:LessonTool,data:ToolSnapshot,answer:Answer,enabled:Boolean,
                         edit:(Answer)->Unit,confirm:()->Unit) {
    val hw=tool==LessonTool.Homework
    var reading by remember { mutableStateOf(false) }
    val available=enabled && !reading
    OutlinedTextField(answer.body,{if(it.length<=tool.limit) edit(answer.copy(body=it))},
        modifier=Modifier.fillMaxWidth().testTag("answer"),enabled=available,minLines=3,maxLines=8,
        label={Text(when(tool) {
            LessonTool.Notes -> tr("ব্যক্তিগত নোট","Private note")
            LessonTool.Ask -> tr("আপনার প্রশ্ন","Your question")
            else -> tr("আপনার উত্তর","Your answer")
        })},shape=RoundedCornerShape(16.dp),
        supportingText={Text(tr(answer.body.length.bangla()+" / "+tool.limit.bangla(),
            answer.body.length.toString()+" / "+tool.limit))})
    if(hw) {
        if(data.hint.isNotBlank()) Label(data.hint,14,color=Muted)
        val bad=answer.link.isNotEmpty() && !Answer(link=answer.link).valid(tool)
        if(data.linkAllowed) OutlinedTextField(answer.link,{if(it.length<=2000) edit(answer.copy(link=it.trim()))},
            modifier=Modifier.fillMaxWidth().testTag("answer-link"),enabled=available,singleLine=true,
            isError=bad,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Uri),
            label={Text(tr("লিংক (ঐচ্ছিক)","Link (optional)"))},shape=RoundedCornerShape(16.dp))
        if(bad) Label(tr("সম্পূর্ণ http বা https লিংক দিন।","Enter a complete http or https link."),
            13,color=MaterialTheme.colorScheme.error)
        if(data.image || data.audio) HomeworkMedia(data,answer.attachment,available,{reading=it}) {
            edit(answer.copy(attachment=it))
        }
    }
    Button(onClick=confirm,enabled=available && answer.valid(tool) && (!hw || data.task.isNotBlank()),
        modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("review-submit")) {
        Text(actionLabel(tool))
    }
}

@Composable
private fun HomeworkMedia(data:ToolSnapshot,file:Attachment?,enabled:Boolean,reading:(Boolean)->Unit,
                          attach:(Attachment?)->Unit) {
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    var failed by remember {mutableStateOf(false)}
    fun choose(uri:Uri?,image:Boolean) {
        if(uri==null) return
        reading(true)
        failed=false
        scope.launch {
            try { attach(Attachment.read(ctx,uri,image)) }
            catch(e:CancellationException) { throw e }
            catch(_:Exception) { failed=true }
            finally { reading(false) }
        }
    }
    val photo=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {choose(it,true)}
    val audio=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {choose(it,false)}
    val mic=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if(it.resultCode==Activity.RESULT_OK) choose(it.data?.data,false)
    }
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        if(file!=null) {
            TextButton(enabled=enabled,onClick={attach(null)}) {
                Text(file.filename+" · "+(file.bytes.size+1023)/1024+" KB  "+tr("সরান","Remove"))
            }
        } else {
            if(data.image) OutlinedButton(enabled=enabled,onClick={
                runCatching {photo.launch(arrayOf("image/jpeg","image/png","image/webp"))}.onFailure {failed=true}
            }) {Text(tr("ছবি · ৫ MB","Image · 5 MB"))}
            if(data.audio) {
                OutlinedButton(enabled=enabled,onClick={
                    runCatching {audio.launch(arrayOf("audio/*"))}.onFailure {failed=true}
                }) {Text(tr("অডিও · ১২ MB","Audio · 12 MB"))}
                OutlinedButton(enabled=enabled,onClick={
                    runCatching {mic.launch(Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION))}.onFailure {failed=true}
                }) {Text(tr("রেকর্ড","Record"))}
            }
        }
    }
    if(failed) Label(tr("সংযুক্তি নেওয়া যায়নি। অন্য ফাইল বাছুন।","Couldn’t add the attachment. Choose a different file."),
        14,color=MaterialTheme.colorScheme.error)
}

@Composable
private fun QuizSteps(data:ToolSnapshot,enabled:Boolean,onAction:(String,Int)->Unit) {
    if(data.question.isNotBlank()) {
        if(data.total>0 && data.at>=0) {
            Label(if(data.progress.isNotBlank()) data.progress else
                tr("প্রশ্ন "+(data.at+1).bangla()+" / "+data.total.bangla(),"Question "+(data.at+1)+" of "+data.total),
                14,FontWeight.Bold,Pine)
            LinearProgressIndicator(progress={(data.at+1).toFloat()/data.total},modifier=Modifier.fillMaxWidth())
            val scroll=rememberScrollState()
            val density=androidx.compose.ui.platform.LocalDensity.current
            LaunchedEffect(data.at) {scroll.scrollTo(with(density) {52.dp.roundToPx()}*(data.at-2).coerceAtLeast(0))}
            Row(Modifier.horizontalScroll(scroll),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                repeat(data.total) { i ->
                    val active=data.at==i
                    val done=data.answered.getOrNull(i)==true
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp))
                        .background(if(active) Pine else if(done) Soft else Paper)
                        .testTag("question-"+i)
                        .selectable(active,enabled=enabled && !active && data.jumps.getOrNull(i)==true,
                            role=Role.Tab) {onAction("jump",i)},contentAlignment=Alignment.Center) {
                        Label(tr((i+1).bangla(),(i+1).toString())+if(done)" ✓" else "",
                            14,FontWeight.Bold,if(active) MaterialTheme.colorScheme.onPrimary else Pine)
                    }
                }
            }
        }
        Label(data.question,19,FontWeight.Bold)
        data.options.forEachIndexed { i,option ->
            val selected=i==data.selected
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if(selected) Soft else Paper)
                .testTag("option-"+i).selectable(selected,enabled=enabled && option.isNotBlank() && data.at>=0,
                    role=Role.RadioButton) {onAction("select",i)}.padding(15.dp),
                verticalAlignment=Alignment.CenterVertically) {
                RadioButton(selected,null,enabled=enabled)
                Label(option,16,modifier=Modifier.padding(start=12.dp))
            }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick={onAction("back",-1)},enabled=enabled && data.back,
                modifier=Modifier.weight(1f).testTag("quiz-back")) {Text(tr("আগের","Previous"))}
            Button(onClick={onAction(if(data.submit) "submit" else "next",-1)},
                enabled=enabled && (data.next || data.submit),modifier=Modifier.weight(1f).testTag("quiz-next")) {
                Text(if(data.submit) actionLabel(LessonTool.Quiz) else tr("পরের প্রশ্ন","Next"))
            }
        }
    }
    if(data.restart && data.confirmed) OutlinedButton(enabled=enabled,onClick={onAction("restart",-1)}) {
        Text(tr("আবার কুইজ দিন","Retake quiz"))
    }
}
