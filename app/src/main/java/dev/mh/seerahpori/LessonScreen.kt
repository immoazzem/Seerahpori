package dev.mh.seerahpori

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.util.Locale
import kotlin.math.roundToInt

fun clock(seconds:Int):String=String.format(Locale.ROOT,"%d:%02d",seconds/60,seconds%60)

@Composable
private fun VideoTile(media:View?,panel:Panel,retry:()->Unit,action:(MediaAction)->Unit,resumeAt:Int,problem:VideoProblem?,modifier:Modifier) {
    Box(modifier.background(Color.Black).testTag("video-panel"),contentAlignment=Alignment.Center) {
        media?.let { surface -> key(surface) { AndroidView(factory={surface},modifier=Modifier.fillMaxSize()) } }
        if(!panel.showing) Surface(Modifier.fillMaxSize(),color=Color(0xFF102A25)) {
            Column(Modifier.fillMaxSize().padding(10.dp),verticalArrangement=Arrangement.Center,
                horizontalAlignment=Alignment.CenterHorizontally) {
                if(panel==Panel.NativeIdle) {
                    Button(onClick={action(MediaAction.Play)},modifier=Modifier.testTag("start-android-video"),
                        colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF99E3C2)),
                        contentPadding=PaddingValues(horizontal=25.dp,vertical=13.dp)) {
                        Mark(Glyph.PLAY,Color(0xFF102A25),21,true)
                        Label(tr("  ভিডিও চালান","  Play lesson"),17,FontWeight.Bold,Color(0xFF102A25))
                    }
                    if(resumeAt>3) TextButton(onClick={action(MediaAction.Resume)}) {
                        Label(tr("আবার চালান ","Resume at ")+clock(resumeAt),14,FontWeight.Medium,Gold)
                    }
                    Label(tr("অ্যান্ড্রয়েড প্লেয়ার","Android player"),13,color=Color(0xFFB3D9CA),
                        modifier=Modifier.padding(top=9.dp))
                } else if(panel==Panel.Loading || panel==Panel.Connecting || panel==Panel.NativeStarting) {
                    CircularProgressIndicator(Modifier.size(29.dp),color=Gold,strokeWidth=3.dp)
                    Label(if(panel==Panel.Loading) tr("ক্লাস লোড হচ্ছে…","Loading lesson…")
                        else tr("ভিডিও প্রস্তুত হচ্ছে…","Starting video player…"),
                        14,color=Color.White,modifier=Modifier.padding(top=10.dp))
                } else {
                    val message=when(panel) {
                        Panel.NativeError -> when(problem) {
                            VideoProblem.Unavailable -> tr("ভিডিওটি এখন পাওয়া যাচ্ছে না","Video unavailable")
                            VideoProblem.Connection -> tr("ভিডিও সার্ভারে সংযোগ করা যায়নি","Couldn’t reach the video server")
                            VideoProblem.Decoder -> tr("ফোনে ভিডিওটি ডিকোড করা যায়নি","This phone couldn’t decode the video")
                            VideoProblem.Protected -> tr("সুরক্ষিত ভিডিওটি চালানো যায়নি","Protected playback failed")
                            VideoProblem.Timeout -> tr("ভিডিও চালু হতে বেশি সময় লাগছে","Video startup timed out")
                            else -> tr("অ্যান্ড্রয়েড প্লেয়ার চালু হয়নি","Android playback failed")
                        }
                        Panel.Login -> tr("ক্লাস দেখতে লগইন করুন","Sign in to view this lesson")
                        Panel.Slow -> tr("প্লেয়ার সাড়া দিচ্ছে না","The player hasn’t responded")
                        Panel.Stalled -> tr("ভিডিও আটকে গেছে","Playback stalled")
                        Panel.Denied -> tr("এই ভিডিওর অনুমতি মেলেনি","Video access was denied")
                        Panel.Network -> tr("ভিডিও সার্ভারে সংযোগ করা যায়নি","Couldn’t reach the video server")
                        Panel.MediaError -> tr("প্লেয়ার ভিডিও চালাতে পারেনি","The player couldn’t play this video")
                        else -> tr("ভিডিও লোড করা যায়নি","Video unavailable")
                    }
                    Label(message,15,color=Color.White)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick=retry,modifier=Modifier.testTag("retry-player")) {
                            Label(if(panel==Panel.Login) tr("লগইন","Sign in")
                                else tr("আবার চেষ্টা করুন","Retry"),15,FontWeight.Bold,Gold)
                        }
                        if(panel==Panel.NativeError) TextButton(onClick={action(MediaAction.Embedded)}) {
                            Label(tr("কোর্স প্লেয়ার","Course player"),15,FontWeight.Medium,Color.White)
                        }
                        if(panel==Panel.Slow) TextButton(onClick={action(MediaAction.Show)}) {
                            Label(tr("প্লেয়ার দেখুন","Show player"),15,FontWeight.Medium,Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LessonScreen(link:String,book:Syllabus?,listError:Boolean,media:View?,panel:Panel,p:Playback,
                 resumeAt:Int,saved:Page?,close:()->Unit,select:(String)->Unit,retry:()->Unit,
                 action:(MediaAction)->Unit,save:suspend (Page,Boolean)->Unit,
                 resources:List<StudyDocument> = emptyList(), signIn:()->Unit={},
                 tools:List<LessonTool> = emptyList(),openQuiz:Boolean=false,consume:()->Unit={},
                 refresh:(()->Unit)?=null,updating:Boolean=false,seek:((Int)->Unit)?=null,
                 nativeFullscreen:Boolean=false,setLessonVolume:((Int)->Unit)?=null,previewCourse:String?=null,
                 openPreviewOutline:(()->Unit)?=null,openPreviewDetails:(()->Unit)?=null) {
    val english=Lang.current
    val pos=book?.at(link) ?: -1
    val active=book?.all?.getOrNull(pos)
    val chapter=book?.sections?.indexOfFirst { it.lessons.contains(active) } ?: -1
    val course=courses.find { it.slug==Student.slug(link) }
    val name=active?.name ?: localizedTitle(link,english) ?: tr("ক্লাস","Lesson")
    var activeTool by remember(link) { mutableStateOf<LessonTool?>(null) }
    fun openTool(tool:LessonTool) { action(MediaAction.Pause);activeTool=tool }
    LaunchedEffect(link,tools,openQuiz) {
        if(openQuiz && LessonTool.Quiz in tools) { consume();openTool(LessonTool.Quiz) }
    }
    val outlineSource=previewCourse?.takeIf { Student.preview(link)?.url==it }
    // A bundled public preview has a stable identity after recreation. A private
    // classroom has no verified account owner until the provider checks it again.
    val publicNote=Student.preview(link)!=null
    var publicEditor by rememberSaveable { mutableStateOf<String?>(null) }
    var publicEditorWasNew by rememberSaveable { mutableStateOf(false) }
    var privateEditor by remember(link) { mutableStateOf(false) }
    var editorVisit by rememberSaveable { mutableIntStateOf(0) }
    val matchesPublicEditor=publicEditor==link && publicEditorWasNew==(saved==null)
    val editing=if(publicNote) matchesPublicEditor else privateEditor
    if(publicEditor!=null && !matchesPublicEditor) SideEffect { publicEditor=null }
    fun closeEditor() { publicEditor=null; privateEditor=false }
    var filter by rememberSaveable(link) { mutableStateOf("") }
    var searching by rememberSaveable(link) { mutableStateOf(false) }
    val focus=LocalFocusManager.current
    val wide=LocalConfiguration.current.screenWidthDp>LocalConfiguration.current.screenHeightDp
    val showPlayer=!searching
    BackHandler(searching && !editing) { searching=false;filter="";focus.clearFocus() }
    fun edit() {
        action(MediaAction.Pause)
        editorVisit++
        if(publicNote) {
            publicEditorWasNew=saved==null
            publicEditor=link
        } else privateEditor=true
    }
    Box(Modifier.fillMaxSize().background(Backdrop)) {
        Column(Modifier.fillMaxSize().then(if(nativeFullscreen) Modifier else Modifier.safeDrawingPadding().imePadding())) {
            if(!nativeFullscreen) Row(Modifier.fillMaxWidth().background(Paper).padding(horizontal=4.dp),
                verticalAlignment=Alignment.CenterVertically) {
                IconAction(Glyph.BACK,tr("ফিরুন","Back"),onClick=close)
                val courseName=course?.let { tr(it.bn,it.en) } ?: tr("আমার কোর্স","My course")
                if(outlineSource!=null && openPreviewOutline!=null && (panel==Panel.NativeIdle || panel==Panel.NativeReady || panel==Panel.Ready)) {
                    Column(Modifier.weight(1f).heightIn(min=48.dp).testTag("preview-course-outline")
                        .clickable(role=androidx.compose.ui.semantics.Role.Button,onClick=openPreviewOutline),
                        verticalArrangement=Arrangement.Center) {
                        Label(courseName,15,FontWeight.SemiBold,lines=1)
                        Label(tr("পুরো পাঠ্যসূচি","Full course outline"),12,FontWeight.Medium,Pine)
                    }
                } else Label(courseName,16,FontWeight.SemiBold,modifier=Modifier.weight(1f),lines=1)
                if(panel==Panel.NativeIdle || panel==Panel.NativeReady || panel==Panel.NativeStarting) {
                    TextButton(onClick={action(MediaAction.Embedded)},modifier=Modifier.testTag("course-player")) {
                        Label(tr("কোর্স প্লেয়ার","Course player"),13,FontWeight.SemiBold,Pine)
                    }
                } else if(panel!=Panel.Login && panel!=Panel.Loading && panel!=Panel.NativeError) {
                    TextButton(onClick={action(MediaAction.Android)},modifier=Modifier.testTag("android-player")) {
                        Label(tr("অ্যান্ড্রয়েড","Android"),13,FontWeight.SemiBold,Pine)
                    }
                }
                if(panel.showing) IconAction(Glyph.REFRESH,tr("প্লেয়ার আবার লোড করুন","Reload player"),onClick=retry)
                IconAction(Glyph.SAVE,tr("সংরক্ষণ","Bookmark"),fill=saved!=null) {
                    if(saved==null) save(Page(link,name),false) else edit()
                }
            }
            val content:@Composable ColumnScope.()->Unit = {
                if(!searching) {
                    Column(Modifier.fillMaxWidth().background(Paper).padding(horizontal=17.dp,vertical=10.dp)) {
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                if(active!=null) {
                                    Label(if(Student.preview(link)!=null) tr("ফ্রি ক্লাস "+active.number.bengaliDigits(),"Free lesson "+active.number.western())
                                        else tr("ক্লাস "+(pos+1).bangla()+" / "+book.all.size.bangla(),"Lesson "+(pos+1)+" of "+book.all.size),
                                        12,FontWeight.SemiBold,Pine)
                                }
                                Label(name,18,FontWeight.Bold,modifier=Modifier.padding(top=2.dp),lines=2)
                            }
                            if(outlineSource!=null && openPreviewDetails!=null &&
                                (panel==Panel.NativeIdle || panel==Panel.NativeReady || panel==Panel.Ready)) {
                                TextButton(onClick=openPreviewDetails,modifier=Modifier.testTag("preview-course-details"),
                                    contentPadding=PaddingValues(horizontal=5.dp,vertical=4.dp)) {
                                    Label(tr("কোর্সের বিস্তারিত","Course details"),13,FontWeight.SemiBold,Pine)
                                }
                            }
                        }
                        if(panel.showing && p.connected) {
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween,
                                modifier=Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                                FilledTonalButton(onClick={action(if(p.playing) MediaAction.Pause else MediaAction.Play)},
                                    modifier=Modifier.testTag("play-pause").padding(end=8.dp),
                                    contentPadding=PaddingValues(horizontal=12.dp,vertical=5.dp)) {
                                    if(!p.playing) Mark(Glyph.PLAY,Pine,15,true)
                                    Label(if(p.playing) tr("বিরতি","Pause") else tr(" চালান"," Play"),14,FontWeight.Bold,Pine)
                                }
                                if(resumeAt>3 && p.seconds<resumeAt) {
                                    TextButton(onClick={ action(MediaAction.Resume) },contentPadding=PaddingValues(4.dp)) {
                                        Label(tr("চালান ","Resume ")+clock(resumeAt),13,FontWeight.Bold,Pine)
                                    }
                                } else Label(clock(p.seconds)+" / "+clock(p.duration),12,FontWeight.Medium,Muted)
                                TextButton(onClick={action(MediaAction.BackTen)},contentPadding=PaddingValues(2.dp)) { Label("−10 s",13,FontWeight.SemiBold,Pine) }
                                TextButton(onClick={action(MediaAction.ForwardTen)},contentPadding=PaddingValues(2.dp)) { Label("+10 s",13,FontWeight.SemiBold,Pine) }
                                TextButton(onClick={action(MediaAction.Speed)},contentPadding=PaddingValues(2.dp)) {
                                    Label(p.rate.toString().removeSuffix(".0")+"×",13,FontWeight.Bold,Pine)
                                }
                            }
                            // Keep horizontal scrub gestures out of the transport row's horizontal scroll.
                            if(p.duration>0 && seek!=null) {
                                var drag by remember(link) { mutableStateOf<Float?>(null) }
                                val seekLabel=tr("ভিডিওর অবস্থান","Video position")
                                Slider(drag ?: p.seconds.coerceIn(0,p.duration).toFloat(),{drag=it},
                                    valueRange=0f..p.duration.toFloat(),
                                    modifier=Modifier.fillMaxWidth().testTag("seek").semantics { contentDescription=seekLabel },
                                    onValueChangeFinished={drag?.let { seek(it.toInt()) };drag=null})
                            }
                            if(panel==Panel.NativeReady && Student.preview(link)!=null) p.quality?.let { quality ->
                                val limit=quality.limit
                                val size=quality.reported
                                Label(tr("রেজোলিউশনের সীমা: "+(limit?.bengaliDigits() ?: "নির্দিষ্ট সীমা নেই"),
                                    "Resolution limit: "+(limit ?: "No fixed limit")),13,color=Muted,
                                    modifier=Modifier.testTag("quality-limit"))
                                Label(tr("প্লেয়ারের দেখানো মাপ: "+(size?.bengaliDigits() ?: "মাপ পাওয়া যায়নি"),
                                    "Player-reported size: "+(size ?: "Not reported")),13,color=Muted,
                                    modifier=Modifier.testTag("quality-reported"))
                            }
                            val level=p.lessonVolume
                            if(panel==Panel.NativeReady && level!=null && setLessonVolume!=null) {
                                val name=tr("ক্লাসের ভলিউম","Lesson volume")
                                val percent=tr(level.bangla()+"%",level.toString()+"%")
                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                                    horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                    Label(tr("ভলিউম","Volume"),13,FontWeight.Medium,Muted)
                                    // Same 5% increments as the official public player. The SDK,
                                    // not a remembered UI preference, owns the displayed value.
                                    Slider(level.toFloat(),{ setLessonVolume((it/5f).roundToInt()*5) },
                                        valueRange=0f..100f,steps=19,
                                        modifier=Modifier.weight(1f).testTag("lesson-volume").semantics {
                                            contentDescription=name;stateDescription=percent
                                        })
                                    Label(percent,13,FontWeight.Medium,Muted,modifier=Modifier.widthIn(min=36.dp))
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(top=7.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                            val prev=book?.neighbor(link,-1)
                            val next=book?.neighbor(link,1)
                            Move(Modifier.weight(1f).testTag("previous"),prev!=null,false,tr("আগের","Previous")) {prev?.let{select(it.link)}}
                            Move(Modifier.weight(1f).testTag("take-note"),true,false,if(tools.isEmpty()) tr("নোট","Notes") else tr("ফোনের নোট","Device note")) {edit()}
                            Move(Modifier.weight(1f).testTag("next"),next!=null,true,tr("পরের","Next")) {next?.let{select(it.link)}}
                        }
                        if(tools.isNotEmpty()) ToolStrip(tools,::openTool)
                    }
                }
                if(book!=null) {
                    if(!searching) {
                        Row(Modifier.fillMaxWidth().padding(start=16.dp,end=8.dp,top=4.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            if(refresh!=null && Student.lesson(link)!=null) {
                                val done=book.all.count {it.done}
                                Row(Modifier.weight(1f).testTag("refresh-progress").clickable(enabled=!updating,onClick=refresh),
                                    verticalAlignment=Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f,fill=false).padding(end=6.dp)) {
                                        Label(tr("পাঠ্যসূচি","Curriculum"),16,FontWeight.Bold,lines=1)
                                        Label(tr(done.bangla()+"/"+book.all.size.bangla()+" সম্পন্ন",
                                            done.toString()+"/"+book.all.size+" complete"),12,color=Muted,lines=1)
                                    }
                                    if(updating) CircularProgressIndicator(Modifier.size(16.dp),strokeWidth=2.dp)
                                    else Mark(Glyph.REFRESH,Pine,16)
                                }
                            } else Label(tr("পাঠ্যসূচি","Curriculum"),18,FontWeight.Bold,modifier=Modifier.weight(1f))
                            if(resources.isNotEmpty()) key(link) {
                                ResourcesButton(resources,{ action(MediaAction.Pause) },signIn)
                            }
                            TextButton(onClick={searching=true;action(MediaAction.Pause)},modifier=Modifier.testTag("search-lessons")) {
                                Mark(Glyph.SEARCH,Pine,18)
                                Label(tr(" খুঁজুন"," Search"),14,FontWeight.SemiBold,Pine)
                            }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            OutlinedTextField(filter,{filter=it.take(80)},singleLine=true,shape=RoundedCornerShape(18.dp),
                                modifier=Modifier.weight(1f).testTag("search-field"),
                                placeholder={Label(tr("ক্লাসের নাম বা নম্বর","Lesson name or number"),14,color=Muted)})
                            IconAction(Glyph.CLOSE,tr("বন্ধ করুন","Close search")) {filter="";searching=false;focus.clearFocus()}
                        }
                    }
                    CourseOutline(book,link,chapter,filter,Modifier.weight(1f)) {
                        focus.clearFocus()
                        searching=false;filter=""
                        if(it!=link) select(it)
                    }
                } else if(listError || (!panel.observing && panel!=Panel.Login)) {
                    TextButton(onClick=retry,modifier=Modifier.padding(15.dp)) {
                        Label(tr("পাঠ্যসূচি আবার লোড করুন","Retry curriculum"),15,FontWeight.SemiBold,Pine)
                    }
                } else if(panel!=Panel.Login) {
                    Label(tr("পাঠ্যসূচি লোড হচ্ছে…","Loading curriculum…"),14,color=Muted,modifier=Modifier.padding(20.dp))
                }
            }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val side=wide && showPlayer
                // Keep VideoTile/AndroidView at the same composition point during rotation:
                // removing it from the window would stop the SDK’s shared playback engine.
                val playerWidth=if(nativeFullscreen) maxWidth else if(side) maxWidth*.48f else minOf(maxWidth,620.dp)
                val playerHeight=if(nativeFullscreen) maxHeight else if(showPlayer) minOf(playerWidth*9/16,if(side) maxHeight else maxHeight*.43f) else 1.dp
                VideoTile(media,panel,retry,action,resumeAt,p.problem,Modifier.align(if(side) Alignment.CenterStart else Alignment.TopCenter)
                    .width(if(showPlayer) playerWidth else 1.dp).height(playerHeight))
                if(!nativeFullscreen) Column(Modifier.fillMaxSize().padding(start=if(side) playerWidth else 0.dp,
                    top=if(!side && showPlayer) playerHeight else 0.dp).background(Backdrop),content=content)
            }
        }
        activeTool?.let { tool -> key(link,tool) { LessonToolDialog(link,name,tool,signIn) {activeTool=null} } }
        if(editing) key(link,editorVisit) {
            // Do not leave an uncommitted private draft in the saved-instance bundle
            // where opening Notes after an unverified account transition could consume it.
            val registry=if(publicNote) LocalSaveableStateRegistry.current else null
            CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                EditPage(saved ?: Page(link,name),saved!=null,::closeEditor) { item,remove ->
                    save(item,remove);closeEditor()
                }
            }
        }
    }
}

@Composable
private fun Move(mod:Modifier,enabled:Boolean,accent:Boolean,label:String,onClick:()->Unit) {
    val color=if(!enabled) Muted.copy(alpha=.62f) else if(accent) MaterialTheme.colorScheme.onPrimary else Pine
    Box(mod.heightIn(min=45.dp).clip(RoundedCornerShape(14.dp)).background(
        if(!enabled) Backdrop else if(accent) Pine else Soft).clickable(enabled=enabled,onClick=onClick),
        contentAlignment=Alignment.Center) {
        Label(label,14,FontWeight.SemiBold,color,Modifier.padding(horizontal=3.dp),1)
    }
}

@Composable
private fun CourseOutline(book:Syllabus,current:String,chapter:Int,filter:String,modifier:Modifier,select:(String)->Unit) {
    val matching=remember(book,filter) {book.search(filter)}
    var expanded by remember(current,chapter) {mutableIntStateOf(chapter)}
    val list=rememberLazyListState()
    LaunchedEffect(current,chapter,filter) {
        if(filter.isBlank() && chapter>=0) {
            val offset=book.sections[chapter].lessons.indexOfFirst {it.link==current}
            list.scrollToItem(chapter+(offset-1).coerceAtLeast(0))
        } else list.scrollToItem(0)
    }
    LazyColumn(modifier.fillMaxWidth().testTag("curriculum"),state=list,
        contentPadding=PaddingValues(start=14.dp,end=14.dp,bottom=25.dp)) {
        if(matching.isEmpty()) item { Label(tr("কোনো ক্লাস পাওয়া যায়নি","No lessons found"),modifier=Modifier.padding(18.dp)) }
        matching.forEach { group ->
            val idx=book.sections.indexOfFirst { original-> original.lessons.any { it.link==group.lessons.first().link } }
            val showing=filter.isNotBlank() || expanded==idx
            item(key="section-"+idx) {
                Row(Modifier.fillMaxWidth().padding(top=7.dp).clip(RoundedCornerShape(14.dp)).background(Soft)
                    .testTag("chapter-"+idx).clickable(enabled=filter.isBlank()) {expanded=if(showing) -1 else idx}
                    .padding(13.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        if(book.sections.size>1) Label(tr("মডিউল "+(idx+1).bangla(),"Module "+(idx+1)),12,FontWeight.Medium,Pine)
                        Label(group.title,15,FontWeight.SemiBold,lines=2)
                    }
                    val completed=group.lessons.count {it.done}
                    Label(tr(completed.bangla()+"/"+group.lessons.size.bangla(),
                        completed.toString()+"/"+group.lessons.size),13,FontWeight.Medium,Pine,Modifier.padding(start=8.dp))
                    Label(if(showing) " −" else " +",20,FontWeight.Medium,Pine)
                }
            }
            if(showing) items(group.lessons,key={it.link}) { row ->
                val selected=row.link==current
                Row(Modifier.fillMaxWidth().padding(top=5.dp).clip(RoundedCornerShape(14.dp)).background(if(selected) Forest else Paper)
                    .clickable { select(row.link) }.padding(horizontal=13.dp,vertical=11.dp), verticalAlignment=Alignment.CenterVertically) {
                    Mark(if(row.done)Glyph.CHECK else Glyph.PLAY,if(selected)Gold else Pine,19,!row.done)
                    Column(Modifier.weight(1f).padding(start=11.dp)) {
                        val n=tr(row.number,row.number.western())
                        val status=when {selected->tr("চলছে","Current");row.done->tr("সম্পন্ন","Completed");else->""}
                        Label(listOf(n,status,if(row.homework) tr("হোমওয়ার্ক","Homework") else "").filter{it.isNotEmpty()}.joinToString("  ·  "),12,FontWeight.Medium,if(selected)Gold else Muted)
                        Label(row.name,15,FontWeight.Medium,if(selected)Color.White else Ink,lines=3)
                    }
                }
            }
        }
    }
}
