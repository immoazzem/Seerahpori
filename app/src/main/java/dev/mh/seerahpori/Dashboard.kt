package dev.mh.seerahpori

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

fun Context.openOutside(link:String, english:Boolean) {
    val intent=Intent(Intent.ACTION_VIEW,Uri.parse(link))
    runCatching { startActivity(intent) }.onFailure {
        Toast.makeText(this,if(english) "No app can open this link." else "লিংক খোলার অ্যাপ পাওয়া যায়নি।",Toast.LENGTH_LONG).show()
    }
}

@Composable
internal fun SummaryCard(title:String, detail:String="", modifier:Modifier=Modifier, content:@Composable ColumnScope.()->Unit={}) {
    Column(modifier.fillMaxWidth().background(Paper,RoundedCornerShape(20.dp)).padding(18.dp),
        verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Label(title,18,FontWeight.Bold)
        if(detail.isNotBlank()) Label(detail,14,color=Muted)
        content()
    }
}

@Composable
internal fun Waiting() {
    Box(Modifier.fillMaxWidth().padding(32.dp),contentAlignment=Alignment.Center) {
        CircularProgressIndicator(Modifier.size(30.dp),color=Pine,strokeWidth=3.dp)
    }
}

@Composable
internal fun LoadError(login:Boolean, retry:()->Unit) {
    SummaryCard(if(login)tr("লগইন করুন","Sign in to continue") else tr("লোড করা যায়নি","Couldn’t load this page"),
        if(login)tr("আপনার কোর্স ও বই দেখুন।","Open your courses and books.")
        else tr("সংযোগ ও প্রবেশাধিকার পরীক্ষা করে আবার চেষ্টা করুন।","Check your connection and access, then retry.")) {
        Action(if(login)tr("লগইন","Sign in") else tr("আবার চেষ্টা করুন","Retry"),onClick=retry)
    }
}

@Composable
internal fun <T:Any> Online(url:String, login:()->Unit, load:(String)->T,
    errorAction:(@Composable ()->Unit)?=null, content:@Composable (T)->Unit) {
    var refresh by remember(url) { mutableIntStateOf(0) }
    key(url,refresh) {
        var result by remember { mutableStateOf<Result<T>?>(null) }
        LaunchedEffect(Unit) {
            result=withContext(Dispatchers.IO) { runCatching { load(url) } }
        }
        val current=result
        when {
            current==null -> Waiting()
            current.isSuccess -> content(current.getOrThrow())
            else -> {
                val expired=current.exceptionOrNull() is SignInNeeded
                LoadError(expired) { if(expired) login() else refresh++ }
                errorAction?.invoke()
            }
        }
    }
}

@Composable
internal fun DashboardLinks(library:Library, open:(String)->Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom=8.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        listOf(Triple(Glyph.BOOK,tr("আমার বই","My books"),StudyRoutes.SHELF),
            Triple(Glyph.QUIZ,tr("কুইজ","Quizzes"),StudyRoutes.QUIZZES),
            Triple(Glyph.LOCK,tr("প্রোফাইল","Profile"),StudyRoutes.PROFILE)).forEach { (icon,title,link) ->
            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Soft)
                .clickable { open(link) }.padding(vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                Mark(icon,Pine,21)
                Spacer(Modifier.height(5.dp))
                Label(title,13,FontWeight.SemiBold,Pine,lines=1)
            }
        }
    }
    if(library.status==LibraryState.Ready) {
        Row(Modifier.fillMaxWidth().padding(bottom=8.dp).testTag("student-services-shortcuts"),
            horizontalArrangement=Arrangement.spacedBy(7.dp)) {
            listOf(Triple(Glyph.LINK,tr("অ্যাফিলিয়েট প্রোগ্রাম","Affiliate program"),StudyRoutes.AFFILIATE),
                Triple(Glyph.HISTORY,tr("ওয়ান-টু-ওয়ান সেশন","One-to-one sessions"),StudyRoutes.SESSIONS),
                Triple(Glyph.BOOK,tr("আমার স্কলারশিপ","Scholarship requests"),StudyRoutes.SCHOLARSHIP_REQUESTS)).forEach { (icon,title,link) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Soft)
                    .clickable { open(link) }.padding(vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Mark(icon,Pine,21)
                    Spacer(Modifier.height(5.dp))
                    Label(title,13,FontWeight.SemiBold,Pine,lines=2)
                }
            }
        }
    }
    if(library.status==LibraryState.Ready) {
        TextButton(onClick={open(StudyRoutes.GIFTS)}) { Label(tr("উপহারের কোর্স","Gift course catalog"),15,FontWeight.SemiBold,Pine) }
    }
    if(library.status==LibraryState.Ready && library.courses.isNotEmpty()) {
        TextButton(onClick={open(StudyRoutes.RANKS)}) { Label(tr("লিডারবোর্ড","Leaderboard"),15,FontWeight.SemiBold,Pine) }
    }
    if(library.courses.isEmpty()) {
        TextButton(onClick={open(Student.MINE)}) { Label(tr("আমার কোর্স","My courses"),15,FontWeight.SemiBold,Pine) }
    }
}

@Composable
private fun Header(title:String, back:(()->Unit)?=null, refresh:(()->Unit)?=null) {
    Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
        if(back!=null) IconAction(Glyph.BACK,tr("ফিরুন","Back"),onClick=back)
        Label(title,23,FontWeight.Bold,modifier=Modifier.weight(1f).padding(start=if(back==null) 18.dp else 2.dp))
        if(refresh!=null) IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh"),onClick=refresh)
    }
}

@Composable
private fun Filters(labels:List<String>, choice:Int, change:(Int)->Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        labels.forEachIndexed { i, label ->
            FilterChip(selected=choice==i,onClick={change(i)},label={Label(label,13,FontWeight.SemiBold,Pine)})
        }
    }
}

private val pageInsets=PaddingValues(start=18.dp,end=18.dp,top=8.dp,bottom=24.dp)
private val pageSpacing=Arrangement.spacedBy(12.dp)

@Composable
internal fun StudentDestination(screen:String, library:Library, sync:()->Unit, open:(String)->Unit, back:()->Unit,
    loadService:((String)->StudentServiceView)?=null,officialService:((String)->Unit)?=null,
    readQuizDocument:(String)->org.jsoup.nodes.Document=Student::fetch,
    readProfileDocument:(String)->org.jsoup.nodes.Document=Student::fetch) {
    var sub by remember(screen) { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val route=sub ?: screen
    val up:()->Unit={ if(sub!=null) sub=null else back() }
    BackHandler(sub!=null,onBack=up)
    if(route==StudyRoutes.SHELF) {
        BookShelf(library,open,sync,up)
        return
    }
    val title=when(route) {
        Student.MINE -> tr("আমার কোর্স","My courses")
        StudyRoutes.PROFILE -> tr("আমার অ্যাকাউন্ট","My account")
        StudyRoutes.QUIZZES -> tr("কোর্সের কুইজ","Course quizzes")
        StudyRoutes.AFFILIATE -> tr("অ্যাফিলিয়েট প্রোগ্রাম","Affiliate program")
        StudyRoutes.GIFTS -> tr("উপহারের কোর্স","Gift course catalog")
        StudyRoutes.SESSIONS -> tr("ওয়ান-টু-ওয়ান সেশন","One-to-one sessions")
        StudyRoutes.SCHOLARSHIP_REQUESTS -> tr("আমার স্কলারশিপ","Scholarship requests")
        else -> tr("লিডারবোর্ড","Leaderboard")
    }
    val login:()->Unit={open(Site.DASHBOARD)}
    val context=LocalContext.current
    val english=Lang.current
    val ticket=remember(route,library.status) {PrivateStudySession.ticket()}
    val current={PrivateStudySession.current(ticket)}
    Column(Modifier.fillMaxSize()) {
        Header(title,up) { refresh++; if(route==Student.MINE || library.status!=LibraryState.Ready) sync() }
        when(library.status) {
            LibraryState.SignedOut -> LoadError(true,login)
            LibraryState.Checking -> Waiting()
            LibraryState.Unavailable -> LoadError(false,sync)
            LibraryState.Ready -> key(refresh) {
                when(route) {
                    Student.MINE -> MyCourses(library,open)
                    StudyRoutes.PROFILE -> Online(route,login,{AccountProfiles.load(library,current,readProfileDocument)}) { profile ->
                        if(!current()) LoadError(true,login) else ProfilePage(profile,library) { if(current()) sub=it }
                    }
                    StudyRoutes.QUIZZES -> Online(route,login,{ EnrolledQuizzes.load(library,current,readQuizDocument) }) { page ->
                        when {
                            !current() -> LoadError(true,login)
                            page is QuizOverview -> CourseQuizzes(page.groups,{ link ->
                                if(current() && page.groups.any { group -> group.entries.any { it.url==link } }) open(link)
                            },{ link ->
                                if(current() && page.groups.any { it.ranks==link }) sub=link
                            },page.summary)
                            else -> SummaryCard(tr("কুইজের তথ্য যাচাই করা যায়নি","Quiz details unavailable"),
                                tr("এই পাতার তথ্য থেকে কুইজের অবস্থা নিশ্চিত করা যায়নি।","This page didn’t confirm your quiz status."))
                        }
                    }
                    StudyRoutes.GIFTS, StudyRoutes.AFFILIATE, StudyRoutes.SESSIONS, StudyRoutes.SCHOLARSHIP_REQUESTS -> Online(route,login,{ url ->
                        if(!current()) throw SignInNeeded()
                        val result=loadService?.invoke(url) ?: StudentServices.load(url,current)
                        if(!current()) throw SignInNeeded()
                        check(result.url==url)
                        result
                    }) { data ->
                        if(!current()) LoadError(true,login) else StudentServiceContent(data,open,{url ->
                            if(current() && url==route && StudentServices.allowed(url)) {
                                if(officialService!=null) officialService(url) else context.openOutside(url,english)
                            }
                        })
                    }
                    else -> Leaderboard(route,library,current,login,readQuizDocument) {
                        if(current()) {
                            sub=null
                            if(screen!=StudyRoutes.QUIZZES) open(StudyRoutes.QUIZZES)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MyCourses(library:Library, open:(String)->Unit,
    loadGroups:()->List<GroupLink> = { StudyPages.groups(Student.fetch(Site.DASHBOARD)) }) {
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val all=library.courses
    val ongoing=all.filter { it.hasKnownProgress && it.done<it.total }
    val done=all.filter { it.hasKnownProgress && it.done==it.total }
    val groups=listOf(all,ongoing,done)
    val context=LocalContext.current
    val en=Lang.current
    var notices by remember(all) { mutableStateOf(emptyList<GroupLink>()) }
    LaunchedEffect(all) {
        if(all.isNotEmpty()) notices=withContext(Dispatchers.IO) {
            runCatching { loadGroups() }.getOrDefault(emptyList())
        }
    }
    LazyColumn(Modifier.fillMaxSize().testTag("course-list"),contentPadding=pageInsets,verticalArrangement=pageSpacing) {
        item {
            val names=listOf(tr("সব","All"),tr("চলমান","Ongoing"),tr("সম্পন্ন","Completed"))
            Filters(names.mapIndexed { i,name -> name+" · "+tr(groups[i].size.bangla(),groups[i].size.toString()) },filter){filter=it}
        }
        if(groups[filter].isEmpty()) item { SummaryCard(tr("কোনো কোর্স নেই","No courses here")) }
        itemsIndexed(groups[filter],key={ index,c -> c.courseSlug ?: index }) { _,c -> EnrolledCard(c) {open(c.resume)} }
        if(notices.isNotEmpty()) item { Label(tr("কোর্সের গ্রুপ","Course groups"),17,FontWeight.Bold) }
        items(notices) { group -> RowItem(Glyph.LINK,group.title,tr("হোয়াটসঅ্যাপে দেখুন ↗","View on WhatsApp ↗")) {
            context.openOutside(group.url,en)
        } }
        item { RowItem(Glyph.BOOK,tr("সব কোর্স দেখুন ↗","Browse courses ↗")) { open(Site.CATALOG) } }
    }
}

@Composable
internal fun ProfilePage(profile:Profile,library:Library,open:(String)->Unit) {
    var visible by remember(profile) { mutableStateOf(false) }
    var expanded by remember(profile) { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().testTag("profile-content"),contentPadding=pageInsets,verticalArrangement=pageSpacing) {
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Forest).padding(22.dp)) {
                Label(tr("শিক্ষার্থী","LEARNER"),12,FontWeight.SemiBold,Gold)
                Label(profile.name,23,FontWeight.Bold,Color.White,Modifier.padding(vertical=6.dp))
                if(profile.joined.isNotEmpty()) Label(profile.joined,14,color=Color(0xFFCCE6D9))
            }
        }
        item {
            SummaryCard(tr("অ্যাকাউন্টের তথ্য","Account details")) {
                profile.fields.forEach { field ->
                    Label(field.label + if(field.locked) tr(" · লগইনের জন্য"," · Sign-in ID") else "",13,color=Muted)
                    Label(if(visible) field.value.ifBlank { "—" } else "•••••••",16,FontWeight.Medium)
                }
                if(profile.google.isNotBlank()) Label("Google · "+if(visible) profile.google else "•••••••",14,FontWeight.Medium,Pine)
                if(profile.fields.isNotEmpty() || profile.google.isNotBlank()) TextButton(onClick={visible=!visible}) {
                    Label(if(visible) tr("লুকান","Hide details") else tr("তথ্য দেখুন","Show details"),14,FontWeight.Bold,Pine)
                }
            }
        }
        item {
            SummaryCard(tr("কোন তথ্য বদলানো যায়","Profile editing options")) {
                if(profile.editing.isEmpty()) {
                    Label(tr("কোন তথ্য বদলানো যায়, ওয়েবসাইট তা নিশ্চিত করেনি।","The website did not confirm which fields you can edit."),14,color=Muted)
                } else {
                    TextButton(onClick={expanded=!expanded},modifier=Modifier.testTag("profile-edit-options")) {
                        Label(if(expanded) tr("বিস্তারিত লুকান","Hide editing options") else tr("বিস্তারিত দেখুন","Show editing options"),14,FontWeight.Bold,Pine)
                    }
                    if(expanded) {
                        Label(tr("এখানে শুধু তথ্য দেখাচ্ছে। এই স্ক্রিন থেকে প্রোফাইল বদলানো হয় না।","Preview only. This screen does not change your profile."),14,color=Muted)
                        profile.editing.forEach { option ->
                            val field=when(option.key) { "name"->tr(option.label,"Name");"mobile"->tr(option.label,"Mobile number");else->tr(option.label,"Email") }
                            val state=if(option.locked) tr("লগইনের পরিচয়, এখান থেকে বদলানো যায় না","Sign-in ID; cannot be changed here") else tr("ওয়েবসাইটে বদলানোর অপশন আছে","Edit option shown on the website")
                            Label(field+" · "+state,14,modifier=Modifier.testTag("profile-setting-"+option.key))
                        }
                    }
                }
            }
        }
        item { RowItem(Glyph.BOOK,tr("আমার কোর্স","My courses"),tr(library.courses.size.bangla()+"টি কোর্স",library.courses.size.toString()+" enrolled")) { open(Student.MINE) } }
        item { RowItem(Glyph.BOOK,tr("আমার বই","My books")) { open(StudyRoutes.SHELF) } }
    }
}

@Composable
internal fun BookShelf(library:Library,open:(String)->Unit,sync:()->Unit,back:(()->Unit)?=null,
    loadShelf:(String)->AccountBookShelf=AccountBookPages::load,
    loadPublicDetail:(String)->PublicBookDetail={PublicBooks.detail(it,PublicBooks.fetch(it))},
    loadReader:(String)->org.jsoup.nodes.Document=Student::fetch) {
    var refresh by remember { mutableIntStateOf(0) }
    var query by remember(library.status) { mutableStateOf("") }
    val ticket=remember(library.status) { PrivateStudySession.ticket() }
    val context=LocalContext.current
    val en=Lang.current
    val login:()->Unit={open(Site.DASHBOARD)}
    Column(Modifier.fillMaxSize().testTag("book-library")) {
        Header(tr("আমার বই","My books"),back) { refresh++; if(library.status!=LibraryState.Ready) sync() }
        Row(Modifier.fillMaxWidth().padding(horizontal=18.dp),horizontalArrangement=Arrangement.End) {
            TextButton(onClick={open(Site.BOOKS)}) { Label(tr("বইয়ের তালিকা","Book catalog"),14,color=Pine) }
        }
        when(library.status) {
            LibraryState.Checking -> Waiting()
            LibraryState.SignedOut -> {
                Column(Modifier.padding(horizontal=18.dp).verticalScroll(rememberScrollState()),verticalArrangement=pageSpacing) {
                    LoadError(true,login)
                }
            }
            LibraryState.Unavailable -> LoadError(false,sync)
            LibraryState.Ready -> key(refresh) {
                Online(StudyRoutes.SHELF,login,loadShelf) { shelf ->
                    var reading by remember(shelf) { mutableStateOf<StudyBook?>(null) }
                    var checking by remember(shelf) { mutableStateOf(false) }
                    var problem by remember(shelf) { mutableStateOf(false) }
                    val scope=rememberCoroutineScope()
                    val current={PrivateStudySession.current(ticket)}
                    val fresh={loadShelf(StudyRoutes.SHELF)}
                    if(checking) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if(problem) Label(tr("বইটির বর্তমান প্রবেশাধিকার যাচাই হয়নি। তালিকা হালনাগাদ করুন।",
                        "Current book access could not be verified. Refresh your library."),13,color=Muted,
                        modifier=Modifier.padding(horizontal=18.dp))
                    AccountBookShelfList(shelf,query,{query=it},
                        {book -> if(current() && shelf.owned.any { it.url==book.url }) reading=book },
                        {book ->
                            if(!checking) {
                                checking=true
                                problem=false
                                scope.launch {
                                    val result=withContext(Dispatchers.IO) {
                                        runCatching { AccountBookAccess.authorize(book.url,shelf,current,fresh) }
                                    }
                                    checking=false
                                    val authorized=result.getOrNull()
                                    if(isActive && current() && authorized!=null) context.openOutside(authorized.url,en)
                                    else problem=true
                                }
                            }
                        },open,{if(current()) context.openOutside(StudyRoutes.SHELF,en)},loadPublicDetail)
                    reading?.let { book ->
                        DocumentDialog(book.title,{
                            AccountBookAccess.document(book.url,shelf,current,fresh,loadReader)
                        },{reading=null},login,current)
                    }
                }
            }
        }
    }
}

@Composable
internal fun CourseQuizzes(groups:List<QuizGroup>,open:(String)->Unit,rank:(String)->Unit,summary:String="") {
    var selected by remember(groups) { mutableIntStateOf(0) }
    var query by remember(groups) { mutableStateOf("") }
    val picked=selected.coerceAtMost(groups.lastIndex)
    val group=groups.getOrNull(picked)
    val state=rememberLazyListState()
    LaunchedEffect(query,picked) { state.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize().testTag("course-quiz-hub"),state=state,contentPadding=pageInsets,verticalArrangement=pageSpacing) {
        if(summary.isNotBlank()) item { Label(summary,15,color=Muted) }
        if(group==null) item { SummaryCard(tr("কুইজের তথ্য যাচাই করা যায়নি","Quiz details unavailable")) }
        if(groups.size>1) item { Filters(groups.map { it.course },picked){selected=it;query=""} }
        if(group!=null) {
            item {
                SummaryCard(group.course,group.progress) {
                    group.stats.forEach { (k,v) ->
                        Row(Modifier.fillMaxWidth()) {
                            Label(k,14,color=Muted,modifier=Modifier.weight(1f))
                            Label(v,14,FontWeight.SemiBold,Pine)
                        }
                    }
                    group.ranks?.let { url -> Action(tr("লিডারবোর্ড","Leaderboard"),Modifier.fillMaxWidth()) {rank(url)} }
                }
            }
            group.next?.let { next -> item { SummaryCard(next.label,next.title,Modifier.testTag("course-next-quiz")) } }
            item {
                Label(tr("কুইজের ক্লাস","Lessons with quizzes"),17,FontWeight.Bold)
                Label(tr("ক্লাসটি খুলতে চাপুন। কুইজ জমা দিতে সাইট ব্যবহার করুন।","Tap to study the lesson. Graded attempts are still on the website."),13,color=Muted)
                OutlinedTextField(query,{query=it.take(100)},singleLine=true,shape=RoundedCornerShape(16.dp),
                    modifier=Modifier.fillMaxWidth().padding(top=9.dp),placeholder={Label(tr("ক্লাসের নাম বা নম্বর","Lesson name or number"),14,color=Muted)})
            }
            val matches=group.entries.filter { (it.number+" "+it.title).western().contains(query.trim().western(),true) }
            if(matches.isEmpty()) item { Label(tr("কোনো ক্লাস পাওয়া যায়নি","No matching lessons"),color=Muted) }
            items(matches,key={it.url}) { row ->
                RowItem(Glyph.QUIZ,row.number+"  "+row.title,row.status.takeUnless { it.contains("দিন") }) {open(row.url)}
            }
        }
    }
}

@Composable
private fun Leaderboard(initial:String,library:Library,current:()->Boolean,login:()->Unit,
    fetch:(String)->org.jsoup.nodes.Document,toQuizzes:()->Unit) {
    var board by remember(initial) { mutableStateOf(initial) }
    Online(board,login,{ url -> RankResult(EnrolledRanking.load(url,library,current,fetch)) }) { result ->
        val ranking=result.ranking
        if(!current()) LoadError(true,login)
        else if(ranking==null) SummaryCard(tr("লিডারবোর্ডের তথ্য যাচাই করা যায়নি","Leaderboard details unavailable"))
        else LazyColumn(Modifier.fillMaxSize().testTag("enrolled-leaderboard"),contentPadding=pageInsets,verticalArrangement=pageSpacing) {
            item {
                Label(ranking.summary,15,color=Muted)
                Label(ranking.title,18,FontWeight.Bold)
                Label(ranking.description,14,color=Muted)
                Filters(ranking.tabs.map { it.first },ranking.active) {
                    if(current()) board=ranking.tabs[it].second
                }
            }
            items(ranking.podium) { RankEntry(it) }
            item {
                Label(ranking.own,14,color=Muted)
                ranking.quizLabel?.let { label ->
                    Action(tr(label,"Open quiz overview"),Modifier.fillMaxWidth().testTag("ranking-to-quizzes")) {
                        if(current()) toQuizzes()
                    }
                }
            }
            item { Label(ranking.listTitle,17,FontWeight.Bold) }
            items(ranking.rows) { RankEntry(it) }
            item { Label(ranking.rule,13,color=Muted) }
        }
    }
}
private data class RankResult(val ranking:Ranking?)

@Composable
private fun RankEntry(row:RankRow) {
    Row(Modifier.fillMaxWidth().background(Paper,RoundedCornerShape(16.dp)).padding(14.dp),
        verticalAlignment=Alignment.CenterVertically) {
        Label(tr(row.place.bengaliDigits(),row.place.western()),17,FontWeight.Bold,Pine,Modifier.widthIn(min=36.dp))
        Column(Modifier.weight(1f)) {
            Label(row.name,15,FontWeight.SemiBold)
            Label(row.detail,12,color=Muted)
        }
        Label(row.points,14,FontWeight.Bold,Pine)
    }
}
