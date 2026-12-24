package dev.mh.seerahpori

import android.content.Context
import android.graphics.Bitmap
import android.print.PrintManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import kotlinx.coroutines.*

@Composable
internal fun ResourcesButton(resources:List<StudyDocument>,pause:()->Unit,login:()->Unit) {
    var choose by remember(resources) { mutableStateOf(false) }
    var selected by remember(resources) { mutableStateOf<StudyDocument?>(null) }
    TextButton(modifier=Modifier.testTag("lesson-resources"),onClick={
        pause()
        if(resources.size==1) selected=resources.first() else choose=true
    }) {
        Mark(Glyph.BOOK,Pine,18)
        Label(tr(" রিসোর্স · "+resources.size.bangla()," Files · "+resources.size),14,FontWeight.Bold,Pine)
    }
    if(choose) AlertDialog(onDismissRequest={choose=false},containerColor=Paper,
        title={Label(tr("ক্লাসের রিসোর্স","Lesson resources"),20,FontWeight.Bold)},
        text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            resources.forEach { item -> RowItem(Glyph.BOOK,item.title) {choose=false;selected=item} }
        }},
        confirmButton={TextButton(onClick={choose=false}) {Label(tr("বন্ধ করুন","Close"),color=Pine)}})
    selected?.let { doc -> DocumentDialog(doc.title,{doc},{selected=null},login) }
}

@Composable
internal fun DocumentDialog(title:String,resolve:()->StudyDocument,close:()->Unit,login:()->Unit,accessCurrent:()->Boolean={true}) {
    val ctx=LocalContext.current
    val en=Lang.current
    val scope=rememberCoroutineScope()
    var attempt by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var doc by remember(attempt) { mutableStateOf<StudyDocument?>(null) }
    var pdf by remember(attempt) { mutableStateOf<StudyPdf?>(null) }
    var error by remember(attempt) { mutableStateOf<Throwable?>(null) }
    var fullscreen by remember { mutableStateOf(false) }
    val dismiss:()->Unit={ if(fullscreen) fullscreen=false else if(!busy) close() }
    LaunchedEffect(attempt) {
        var opened:StudyPdf?=null
        try {
            fun verifyAccess() { if(!accessCurrent()) throw SignInNeeded() }
            verifyAccess()
            val meta=withContext(Dispatchers.IO) { resolve() }
            verifyAccess()
            doc=meta
            val link=checkNotNull(meta.download)
            withContext(Dispatchers.IO) {
                opened=StudyPdf.open(ctx.applicationContext,link) { ensureActive(); verifyAccess() }
            }
            verifyAccess()
            pdf=opened
            awaitCancellation()
        } catch(c:CancellationException) { throw c }
        catch(e:Exception) { error=e }
        finally { withContext(NonCancellable+Dispatchers.IO) { opened?.close() } }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { target ->
        val file=pdf
        if(target!=null && file!=null && accessCurrent()) {
            busy=true
            scope.launch {
                val ok=withContext(Dispatchers.IO) {
                    runCatching { checkNotNull(ctx.contentResolver.openOutputStream(target,"wt")).use { out ->
                        file.export(out) { !isActive || !accessCurrent() }
                    } }.isSuccess
                }
                busy=false
                val message=if(ok) {if(en) "PDF saved" else "পিডিএফ সংরক্ষিত হয়েছে"}
                    else if(en) "Couldn’t save the PDF" else "পিডিএফ সংরক্ষণ করা যায়নি"
                Toast.makeText(ctx,message,Toast.LENGTH_LONG).show()
            }
        }
    }
    Dialog(onDismissRequest=dismiss,properties=DialogProperties(usePlatformDefaultWidth=false,securePolicy=SecureFlagPolicy.SecureOn)) {
        Surface(Modifier.fillMaxSize().testTag("native-reader"),color=Backdrop) {
            Column(Modifier.safeDrawingPadding()) {
                val file=pdf
                if(!fullscreen) Row(Modifier.fillMaxWidth().background(Paper),verticalAlignment=Alignment.CenterVertically) {
                    IconAction(Glyph.BACK,tr("ফিরুন","Back"),onClick=dismiss)
                    Label(title,16,FontWeight.Bold,modifier=Modifier.weight(1f),lines=2)
                    if(file!=null) IconAction(Glyph.FULL,tr("পূর্ণপর্দা","Full screen")) {fullscreen=true}
                }
                if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center) {
                    when {
                        file!=null -> ReaderPages(file,fullscreen) {fullscreen=!fullscreen}
                        error!=null -> Column(Modifier.padding(18.dp).verticalScroll(rememberScrollState())) {
                            val expired=error is SignInNeeded
                            val changed=error is BookAccessChanged
                            val unknown=error is ReaderControlsUnverified
                            val viewOnly=doc?.view!=null && doc?.download==null
                            val title=when {
                                expired -> tr("আবার লগইন করুন","Sign in again")
                                changed -> tr("বইটি বর্তমান তালিকায় নেই","Book access changed")
                                unknown -> tr("রিডারের নিয়ম যাচাই করা যায়নি","Reader controls not verified")
                                viewOnly -> tr("শুধু দেখার অনুমতি","View-only document")
                                else -> tr("পিডিএফ খোলা যায়নি","Couldn’t open this PDF")
                            }
                            val hint=when {
                                changed -> tr("তালিকায় ফিরে হালনাগাদ করুন।","Return to your library and refresh.")
                                unknown -> tr("তালিকায় ফিরে অফিসিয়াল রিডারে খুলুন।","Return to the shelf and use Open official reader.")
                                viewOnly -> tr("ড্রাইভে দেখুন। এই ফাইলের ডাউনলোড অনুমতি দেওয়া হয়নি।","Open the provider view in Drive. No download option was supplied.")
                                doc?.view!=null -> tr("ড্রাইভে লগইন বা অনুমতি লাগতে পারে।","Google Drive may require sign-in or permission.")
                                else -> tr("সংযোগ ও বইটির অনুমতি পরীক্ষা করুন।","Check your connection and access.")
                            }
                            SummaryCard(title,hint) {
                                when {
                                    expired -> Action(tr("লগইন","Sign in")) { close(); login() }
                                    changed || unknown -> Action(tr("তালিকায় ফিরুন","Return to library")) {close()}
                                    viewOnly -> Unit
                                    else -> Action(tr("আবার চেষ্টা করুন","Retry")) {attempt++}
                                }
                            }
                        }
                        else -> Waiting()
                    }
                }
                if(!fullscreen && doc!=null) Row(Modifier.fillMaxWidth().background(Paper)
                    .horizontalScroll(rememberScrollState()).padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically) {
                    if(file!=null && doc?.download!=null) {
                        TextButton(enabled=!busy,onClick={
                            if(!accessCurrent()) {close(); return@TextButton}
                            val name=title.filter { it.isLetterOrDigit() || it in " _-" }.take(90).trim().ifEmpty { "Study" }
                            runCatching { save.launch(name+".pdf") }.onFailure { unavailable(ctx,en) }
                        }) { Mark(Glyph.DOWNLOAD,Pine,18); Label(tr(" সংরক্ষণ"," Save PDF"),14,FontWeight.Bold,Pine) }
                        if(doc?.print==true) TextButton(enabled=!busy,onClick={
                            if(!accessCurrent()) {close(); return@TextButton}
                            runCatching { ctx.getSystemService(PrintManager::class.java).print(title,BookPrintAdapter(file,title,accessCurrent),null) }
                                .onFailure { unavailable(ctx,en) }
                        }) { Label(tr("প্রিন্ট","Print"),14,FontWeight.SemiBold,Pine) }
                    }
                    doc?.view?.let { link -> TextButton(onClick={if(accessCurrent()) ctx.openOutside(link,en) else close()}) {
                        Label(tr("ড্রাইভে খুলুন ↗","Open in Drive ↗"),14,FontWeight.SemiBold,Pine)
                    } }
                    if(error!=null && doc?.download!=null) TextButton(onClick={if(accessCurrent()) ctx.openOutside(doc!!.download!!,en) else close()}) {
                        Label(tr("ডাউনলোড ↗","Download ↗"),14,FontWeight.SemiBold,Pine)
                    }
                }
            }
        }
    }
}

private fun unavailable(context:Context,en:Boolean) {
    Toast.makeText(context,if(en) "No compatible app available" else "প্রয়োজনীয় অ্যাপ পাওয়া যায়নি",Toast.LENGTH_LONG).show()
}

@Composable
private fun ReaderPages(pdf:StudyPdf,fullscreen:Boolean,toggle:()->Unit) {
    var page by remember(pdf) { mutableIntStateOf(0) }
    var jump by remember { mutableStateOf(false) }
    var render by remember { mutableIntStateOf(0) }
    var bitmap by remember(page,render) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(page,render) { mutableStateOf(false) }
    var scale by remember(page) { mutableFloatStateOf(1f) }
    var offset by remember(page) { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    fun move(delta:Int) { page=(page+delta).coerceIn(0,pdf.count-1) }
    fun zoomTo(value:Float,pan:Offset=Offset.Zero) {
        scale=value.coerceIn(1f,5f)
        val x=size.width*(scale-1)/2
        val y=size.height*(scale-1)/2
        offset=Offset((offset.x+pan.x).coerceIn(-x,x),(offset.y+pan.y).coerceIn(-y,y))
    }
    LaunchedEffect(page,render) {
        val index=page
        try { bitmap=withContext(Dispatchers.IO) { pdf.page(index) } }
        catch(c:CancellationException) { throw c }
        catch(_:Exception) { failed=true }
    }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().background(Color(0xff18231f)).clipToBounds()
            .onSizeChanged { size=it;zoomTo(1f) }
            .pointerInput(page,fullscreen) { detectTapGestures(onDoubleTap={zoomTo(if(scale>1f) 1f else 2f)},onTap={if(fullscreen) toggle()}) }
            .pointerInput(page,pdf) {
                var drag=0f
                detectTransformGestures { _,pan,zoom,_ ->
                    if(scale==1f && zoom==1f) {
                        drag+=pan.x
                        if(kotlin.math.abs(drag)>size.width*.22f) { move(if(drag<0) 1 else -1);drag=0f }
                    } else zoomTo(scale*zoom,pan)
                }
            },contentAlignment=Alignment.Center) {
            val image=bitmap
            if(image!=null) Image(image.asImageBitmap(),tr("পৃষ্ঠা "+(page+1).bangla(),"Page "+(page+1)),
                Modifier.fillMaxSize().graphicsLayer { scaleX=scale;scaleY=scale;translationX=offset.x;translationY=offset.y })
            else if(failed) Action(tr("আবার চেষ্টা করুন","Retry")) { render++ }
            else CircularProgressIndicator(color=Gold)
        }
        if(!fullscreen) Row(Modifier.fillMaxWidth().background(Paper).padding(horizontal=4.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            IconButton(enabled=page>0,onClick={move(-1)}) { Text("‹",fontSize=30.sp) }
            TextButton(onClick={jump=true}) {
                Label(tr((page+1).bangla()+" / "+pdf.count.bangla(),(page+1).toString()+" / "+pdf.count),15,FontWeight.Bold,Pine)
            }
            IconButton(onClick={zoomTo(scale/1.35f)}) { Label("−",22,FontWeight.Medium,Pine) }
            IconButton(onClick={zoomTo(scale*1.35f)}) { Label("+",22,FontWeight.Medium,Pine) }
            IconButton(enabled=page+1<pdf.count,onClick={move(1)}) { Text("›",fontSize=30.sp) }
        }
    }
    if(jump) {
        var input by remember { mutableStateOf("") }
        val target=input.western().toIntOrNull()?.takeIf {it in 1..pdf.count}
        AlertDialog(onDismissRequest={jump=false},containerColor=Paper,title={Label(tr("পৃষ্ঠা নম্বর","Page number"),20,FontWeight.Bold)},
            text={OutlinedTextField(input,{input=it.filter(Char::isDigit).take(6)},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true)},
            confirmButton={TextButton(enabled=target!=null,onClick={page=(target ?: 1)-1;jump=false}){Text(tr("যান","Go"))}},
            dismissButton={TextButton(onClick={jump=false}){Text(tr("বাতিল","Cancel"))}})
    }
}
