package dev.mh.seerahpori

import android.content.Intent
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import android.os.Bundle
import android.widget.Toast
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// The editor must retain its draft when the device shelf cannot be safely rewritten.
private class BookmarkShelfWriteRefused : RuntimeException()

class MainActivity internal constructor(private val readEnrollmentPage:(String)->org.jsoup.nodes.Document) : ComponentActivity() {
    // Android's launcher uses the standard no-argument constructor and the existing account transport.
    constructor():this(Student::fetch)

    private lateinit var store: StudyStore
    private var english by mutableStateOf(false)
    private var saved by mutableStateOf<List<Page>>(emptyList())
    private var recent by mutableStateOf<Page?>(null)
    private var clearing by mutableStateOf(false)
    private var account by mutableStateOf(DashboardSnapshot())
    private var job:Job? = null

    private fun loadCourses() {
        if(clearing) return
        job?.cancel()
        account=account.checking()
        val generation=account.generation
        val ticket=store.historyTicket()
        job=lifecycleScope.launch {
            val data=withContext(Dispatchers.IO) { Student.library(readEnrollmentPage) }
            if(isActive && generation==account.generation) {
                if(data.status==LibraryState.SignedOut) {
                    store.resetPrivateHistory(ticket)
                    refresh()
                }
                account=account.finish(generation,data)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = StudyStore(this)
        english = store.english
        // Resolve a restored existing editor against the current on-device shelf on its first frame.
        saved = store.all()
        setContent {
            StudyTheme(english) {
                Shell(saved, recent, clearing, account.library, ::loadCourses, ::open, {
                    english = !english
                    store.english = english
                }, { page, remove ->
                    val changed = if (remove) store.remove(page.link) else store.save(page)
                    if (!changed) throw BookmarkShelfWriteRefused()
                    refresh()
                }, ::clearSession,account.generation)
            }
        }
    }
    private fun open(url:String) {
        if(clearing || !Site.trusted(url)) return
        val link=Student.lesson(url) ?: url
        when {
            Student.isMedia(link) -> startActivity(Intent(this,ClassroomActivity::class.java)
                .putExtra(ClassroomActivity.URL,link).putExtra("openQuiz",url==link+"#quiz"))
            Student.isLibrary(link) -> {
                // Drop stale private data and reload the active screen after re-authentication.
                job?.cancel()
                account=account.checking()
                store.resetPrivateHistory()
                refresh()
                startActivity(Intent(this,LoginActivity::class.java))
            }
            link in listOf(Site.BOOKS,Site.QUIZ,Site.POLICY,Site.TERMS,Site.REFUND,Site.CATALOG,PublicHelp.ROOT,
                Site.WORKSHOPS,Site.GIFT,Site.SCHOLARSHIP,Site.SCHOLARSHIP_APPLY,PublicCampaign.URL) ||
                PublicBookRoutes.detail(link)==link || PublicCourseRoutes.detail(link)==link || courses.any { it.url==link } ->
                openOutside(link,english)
            else -> Unit
        }
    }
    override fun onResume() {
        super.onResume()
        refresh()
        loadCourses()
    }
    private fun refresh() { saved = store.all(); recent = store.playbackRecent() }
    private fun clearSession() {
        clearing = true
        job?.cancel()
        account=account.signOut()
        store.resetPrivateHistory()
        store.clearPosition()
        store.clearRecent()
        refresh()
        val browser = WebView(this)
        browser.clearCache(true)
        browser.clearHistory()
        browser.clearFormData()
        browser.destroy()
        WebStorage.getInstance().deleteAllData()
        CookieManager.getInstance().removeAllCookies {
            CookieManager.getInstance().flush()
            clearing = false
        }
    }
}

@Composable
internal fun Shell(saved: List<Page>, recent: Page?, clearing: Boolean, library: Library, sync: () -> Unit, launch: (String) -> Unit,
                  toggleLanguage: () -> Unit, change: (Page, Boolean) -> Unit, clear: () -> Unit,
                  accountGeneration:Int=0,loadStudentService:((String)->StudentServiceView)?=null,
                  openOfficialStudentService:((String)->Unit)?=null,loadDiscovery:(String)->DiscoveryInfo=PublicDiscovery::load,
                  readQuizDocument:(String)->org.jsoup.nodes.Document=Student::fetch,
                  readProfileDocument:(String)->org.jsoup.nodes.Document=Student::fetch,
                  loadPublicPractice:(String)->PracticeInfo={ PublicServices.practice(PublicServices.fetch(it)) },
                  loadPublicBookList:(String)->PublicBookShelf = {PublicBooks.shelf(PublicBooks.fetch(it))},
                  loadPublicBookDetail:(String)->PublicBookDetail = {PublicBooks.detail(it,PublicBooks.fetch(it))},
                  loadPublicCourseList:(String)->PublicCourseIndex = PublicCourseCategories::load,
                  loadPublicCourseDetail:(String)->PublicCourseDetail = PublicCourseDetails::load,
                  readCampaignDocument:(String)->org.jsoup.nodes.Document=CampaignCounts::fetch,
                  loadLearning: () -> LearningGuide = PublicLearning::fetch) {
    val bookmarkContext=LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var detail by rememberSaveable { mutableIntStateOf(-1) }
    var guideDetails by rememberSaveable(detail) { mutableStateOf(false) }
    val guideState=key(detail) { rememberSaveableStateHolder() }
    // Keep only which device bookmark is open. EditPage owns the bounded, uncommitted fields;
    // the library is written only by its explicit Save or Delete action.
    var editLink by rememberSaveable { mutableStateOf<String?>(null) }
    var newPublicBookmark by rememberSaveable { mutableStateOf(false) }
    var editorVisit by rememberSaveable { mutableIntStateOf(0) }
    val openEditor:(Page)->Unit={ page ->
        newPublicBookmark=saved.none { it.link==page.link }
        editorVisit++
        editLink=page.link
    }
    val edit=editLink?.let { link ->
        val existing=saved.firstOrNull { it.link==link }
        if(!newPublicBookmark) existing
        else if(existing==null && Student.preview(link)!=null) localizedTitle(link,Lang.current)?.let { Page(link,it) }
        else null
    }
    // A removed bookmark is not a new draft. A replacement at the same URL must start a fresh visit.
    if(editLink!=null && edit==null) SideEffect { editLink=null }
    val homeScroll = rememberLazyListState()
    var screen by rememberSaveable { mutableStateOf("") }
    var publicCatalog by rememberSaveable { mutableStateOf(false) }
    var publicCourses by rememberSaveable { mutableStateOf(false) }
    var publicLearning by rememberSaveable { mutableStateOf(false) }
    // Keep the guest guide's list position while a child is open, but not for a new guide visit.
    val learningPosition=key(publicLearning) { rememberLazyListState() }
    val learningVisit=remember(publicLearning) { LearningGuideVisit() }
    var publicHelp by rememberSaveable { mutableStateOf(false) }
    var publicService by rememberSaveable { mutableStateOf("") }
    var afterLogin by rememberSaveable { mutableStateOf("") }
    val ready = library.status==LibraryState.Ready
    LaunchedEffect(library.status,clearing) {
        if(clearing) { screen=""; afterLogin=""; publicCatalog=false; publicCourses=false; publicHelp=false; publicLearning=false; publicService="" }
        else if(ready && afterLogin.isNotEmpty()) { screen=afterLogin; afterLogin="" }
        else if(library.status==LibraryState.SignedOut) afterLogin=""
    }
    val open:(String)->Unit = { url ->
        if(!clearing) when {
            url==Site.BOOKS -> publicCatalog=true
            url==Site.CATALOG -> publicCourses=true
            url==PublicHelp.ROOT -> publicHelp=true
            url==PublicLearning.SECTION -> publicLearning=true
            PublicServices.allowed(url) || PublicDiscovery.allowed(url) -> publicService=url
            url==Site.DASHBOARD -> launch(Site.DASHBOARD)
            url==Student.MINE || StudyRoutes.allowed(url) -> {
                if(library.status==LibraryState.SignedOut) {
                    afterLogin=url
                    launch(Site.DASHBOARD)
                } else screen=url
            }
            screen==StudyRoutes.QUIZZES && Student.lesson(url)==url -> launch(url+"#quiz")
            else -> launch(url)
        }
    }
    val back:()->Unit = {
        when {
            publicService.isNotEmpty() -> publicService=""
            publicHelp -> publicHelp=false
            publicCourses -> publicCourses=false
            publicCatalog -> publicCatalog=false
            publicLearning -> publicLearning=false
            screen.isNotEmpty() -> screen=""
            guideDetails -> guideDetails=false
            detail>=0 -> detail=-1
            else -> tab=0
        }
    }
    BackHandler(enabled = publicLearning || publicService.isNotEmpty() || publicHelp || publicCourses || publicCatalog || screen.isNotEmpty() || detail >= 0 || tab != 0,onBack=back)
    Surface(Modifier.fillMaxSize(), color = Backdrop) {
        Column(Modifier.safeDrawingPadding().fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).widthIn(max = 640.dp).fillMaxWidth()) {
                when {
                    PublicDiscovery.allowed(publicService) -> PublicDiscoveryPage(publicService,back,open,launch,loadPublicCourseList,loadPublicCourseDetail,readCampaignDocument,loadDiscovery)
                    publicService.isNotEmpty() -> PublicServicesPage(publicService,back,launch,loadPractice=loadPublicPractice)
                    publicHelp -> PublicHelpPage(back,launch)
                    publicCourses -> PublicCourseCatalog(back,launch,loadPublicCourseList,loadPublicCourseDetail,
                        loadBookList=loadPublicBookList,loadBookDetail=loadPublicBookDetail)
                    publicCatalog -> PublicBookCatalog(back,launch,loadPublicBookList,loadPublicBookDetail)
                    publicLearning -> PublicLearningPage(back,open,launch,position=learningPosition,visit=learningVisit,load=loadLearning)
                    screen.isNotEmpty() -> key(accountGeneration) { StudentDestination(screen,library,sync,open,back,loadStudentService,openOfficialStudentService,readQuizDocument,readProfileDocument) }
                    guideDetails && detail in courses.indices -> {
                        // Restore only which public guide was opened, not a nested destination
                        // that could be drawn before the catalog has checked that course again.
                        CompositionLocalProvider(LocalSaveableStateRegistry provides null) {
                            PublicCourseCatalog(back,launch,loadPublicCourseList,loadPublicCourseDetail,
                                loadBookList=loadPublicBookList,loadBookDetail=loadPublicBookDetail,fromGuide=courses[detail].url)
                        }
                    }
                    detail >= 0 -> guideState.SaveableStateProvider("lesson-list") {
                        CoursePage(detail,saved,library.status,back,{ url ->
                            if(url==courses[detail].url) guideDetails=true else open(url)
                        },openEditor)
                    }
                    tab == 0 -> Home(homeScroll, recent, library, sync, open, toggleLanguage) { detail = it }
                    tab == 1 -> key(accountGeneration) { BookShelf(library,open,sync) }
                    tab == 2 -> SavedPage(saved, open, openEditor) { tab = 0 }
                    else -> Settings(library.status, clearing, toggleLanguage, open, clear)
                }
            }
            if (!publicLearning && publicService.isEmpty() && !publicHelp && !publicCourses && !publicCatalog && detail < 0 && screen.isEmpty()) BottomBar(tab) { tab = it }
        }
        edit?.let { page -> key(page.link,editorVisit) {
            EditPage(page, saved.any { it.link == page.link }, { editLink = null }) { updated, remove ->
                try {
                    change(updated, remove)
                    editLink = null
                } catch (_: BookmarkShelfWriteRefused) {
                    Toast.makeText(bookmarkContext,tr("সংরক্ষিত নোট নিরাপদে বদলানো যাচ্ছে না। আগের তথ্য অপরিবর্তিত আছে।","Saved notes could not be safely changed. Previous data is unchanged."),Toast.LENGTH_LONG).show()
                }
            }
        } }
    }
}

@Composable
private fun BottomBar(selectedTab: Int, select: (Int) -> Unit) {
    val names = listOf(tr("হোম","Home"), tr("বই","Library"), tr("সংরক্ষিত","Saved"), tr("সেটিংস","Settings"))
    val icons = listOf(Glyph.HOME, Glyph.BOOK, Glyph.SAVE, Glyph.GEAR)
    Column(Modifier.background(Paper)) {
        HorizontalDivider(color = Line)
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            names.forEachIndexed { index, name ->
                val active = index == selectedTab
                val color = if (active) Pine else Muted
                Column(Modifier.weight(1f).semantics { selected = active; role = Role.Tab }
                    .clickable { select(index) }.padding(vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(Modifier.size(58.dp,30.dp).background(if (active) Soft else Color.Transparent,CircleShape),
                        contentAlignment = Alignment.Center) { Mark(icons[index],color,21) }
                    Label(name,12, if (active) FontWeight.Bold else FontWeight.Medium,color)
                }
            }
        }
    }
}

@Composable
private fun Home(scroll: LazyListState, recent: Page?, library: Library, sync: () -> Unit, open: (String) -> Unit, toggle: () -> Unit, detail: (Int) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().testTag("home-list"),state = scroll,contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(bottom = 18.dp),verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(43.dp).background(Forest, RoundedCornerShape(14.dp)),contentAlignment = Alignment.Center) {
                    Mark(Glyph.BOOK,Gold,26)
                }
                Spacer(Modifier.width(12.dp))
                Label(tr("সীরাহ পড়ি","Seerahpori"),25,FontWeight.Bold,modifier = Modifier.weight(1f))
                Surface(onClick = toggle, shape = CircleShape, border = BorderStroke(1.dp,Line),color = Paper) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp),verticalAlignment = Alignment.CenterVertically) {
                        Mark(Glyph.GLOBE, Pine,17)
                        Spacer(Modifier.width(6.dp))
                        Label(tr("EN","বাংলা"),13,FontWeight.SemiBold,Pine)
                    }
                }
            }
            if(library.status==LibraryState.Ready || library.courses.isNotEmpty()) {
                DashboardLinks(library,open)
            }
            if (library.courses.isNotEmpty()) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Label(tr("আমার কোর্স","My courses"),20,FontWeight.Bold,modifier=Modifier.weight(1f))
                    TextButton(onClick={open(Student.MINE)}) { Label(tr("সব দেখুন","See all"),14,FontWeight.SemiBold,Pine) }
                    IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh"),onClick=sync)
                }
                library.courses.forEach { item ->
                    EnrolledCard(item) { open(item.resume) }
                    Spacer(Modifier.height(10.dp))
                }
            } else when(library.status) {
                LibraryState.Ready -> RowItem(Glyph.BOOK,tr("কোনো কোর্স পাওয়া যায়নি","No enrolled courses found"),
                    tr("আবার দেখুন","Refresh courses"),sync)
                LibraryState.Unavailable -> {
                    RowItem(Glyph.REFRESH,tr("কোর্স লোড করা যায়নি","Couldn’t load your courses"),
                        tr("সংযোগ পরীক্ষা করে আবার চেষ্টা করুন","Check your connection and retry"),sync)
                    TextButton(onClick={open(Site.DASHBOARD)}) { Label(tr("আবার লগইন","Sign in again"),14,color=Pine) }
                }
                LibraryState.SignedOut -> DashboardCard { open(Site.DASHBOARD) }
                LibraryState.Checking -> SummaryCard(
                    tr("কোর্সের তালিকা লোড হচ্ছে…","Checking your courses…"),
                    modifier=Modifier.semantics { liveRegion=LiveRegionMode.Polite }
                ) { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            }
            if(recent!=null && Student.isMedia(recent.link) &&
                library.courses.none { it.resume==recent.link } &&
                (Student.preview(recent.link)!=null || library.courses.any { it.courseSlug==Student.slug(recent.link) })) {
                Spacer(Modifier.height(14.dp))
                RowItem(Glyph.HISTORY, tr("সর্বশেষ ক্লাস","Last lesson"), localizedTitle(recent.link,Lang.current) ?: recent.title) {
                    open(recent.link)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Label(tr("ফ্রি ক্লাস","Free lessons"),21,FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { open(Site.CATALOG) },contentPadding = PaddingValues(horizontal = 3.dp)) {
                    Label(tr("সব কোর্স","All courses"),14,FontWeight.SemiBold,Pine)
                    Spacer(Modifier.width(5.dp))
                    Mark(Glyph.GO,Pine,17)
                }
            }
        }
        itemsIndexed(courses) { i, course ->
            Surface(onClick = { detail(i) },Modifier.fillMaxWidth().testTag("course-$i"),shape = RoundedCornerShape(20.dp),
                color = Paper, border = BorderStroke(1.dp,Line)) {
                Row(Modifier.padding(12.dp),verticalAlignment = Alignment.CenterVertically) {
                    Cover(i)
                    Column(Modifier.padding(horizontal = 14.dp).weight(1f),verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Label(tr(course.bn,course.en),16,FontWeight.SemiBold,lines = 3)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(17.dp).background(Soft,CircleShape),contentAlignment = Alignment.Center) {
                                Mark(Glyph.PLAY,Pine,12,true)
                            }
                            Spacer(Modifier.width(6.dp))
                            Label(tr(course.samples.size.bangla()+"টি ফ্রি ক্লাস",course.samples.size.toString()+" free lessons"),13,FontWeight.Medium,Muted)
                        }
                    }
                    Mark(Glyph.NEXT,Muted,19)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp),horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(Glyph.QUIZ to tr("ফ্রি কুইজ","Practice"), Glyph.BOOK to tr("বই","Books")).forEachIndexed { i,pair ->
                    Row(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Soft)
                        .clickable { open(if (i == 0) Site.QUIZ else Site.BOOKS) }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Mark(pair.first, Pine,21)
                        Spacer(Modifier.width(10.dp))
                        Label(pair.second,15,FontWeight.SemiBold,Pine)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Action(tr("সীরাহ পড়িতে যেভাবে শিখবেন","How learning works"),Modifier.fillMaxWidth().testTag("home-learning"),onClick={open(PublicLearning.SECTION)})
            Spacer(Modifier.height(8.dp))
            Action(tr("সহায়তা ও যোগাযোগ","Help and contact"),Modifier.fillMaxWidth(),onClick={open(PublicHelp.ROOT)})
            Spacer(Modifier.height(12.dp))
            RowItem(Glyph.BOOK,tr("কর্মশালা","Workshops")) { open(Site.WORKSHOPS) }
            Spacer(Modifier.height(8.dp))
            RowItem(Glyph.BOOK,tr("উপহার","Gifts")) { open(Site.GIFT) }
            Spacer(Modifier.height(8.dp))
            RowItem(Glyph.BOOK,tr("বৃত্তি","Scholarships")) { open(Site.SCHOLARSHIP) }
        }
    }
}

@Composable
private fun DashboardCard(open: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 186.dp).clip(RoundedCornerShape(25.dp))
        .background(Brush.linearGradient(listOf(Forest,Color(0xFF07584E))))
        .testTag("my-courses").clickable(onClick = open)) {
        Box(Modifier.matchParentSize(),contentAlignment = Alignment.CenterEnd) {
            Skyline(Modifier.fillMaxWidth(.465f).fillMaxHeight())
        }
        Column(Modifier.fillMaxWidth(.63f).padding(start = 21.dp,top = 21.dp,bottom = 20.dp)) {
            Label(tr("আমার কোর্স","My courses"),26,FontWeight.Bold, Color.White)
            Spacer(Modifier.height(5.dp))
            Label(tr("আপনার পাঠ ও অগ্রগতি দেখুন","See your classes and progress"),14,FontWeight.Medium,Color(0xFFD2EDE0))
            Spacer(Modifier.height(19.dp))
            Row(Modifier.clip(CircleShape).background(Gold).padding(horizontal = 15.dp,vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Label(tr("লগইন করুন","Sign in"),15,FontWeight.Bold,Color(0xFF193F34))
                Spacer(Modifier.width(10.dp))
                Mark(Glyph.GO, Forest,18)
            }
        }
    }
}

@Composable
fun EnrolledCard(item:Enrollment,open:()->Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp))
        .background(Brush.linearGradient(listOf(Forest,Color(0xFF086559))))
        .testTag("enrolled-course").then(if(item.resume.isNotEmpty()) Modifier.clickable(onClick=open)
            else Modifier.semantics(mergeDescendants=true) {})) {
        Box(Modifier.matchParentSize(),contentAlignment=Alignment.TopEnd) {
            Skyline(Modifier.fillMaxWidth(.35f).height(134.dp))
        }
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Label(item.name,21,FontWeight.Bold,Color.White,Modifier.fillMaxWidth(.70f),3)
            Spacer(Modifier.height(10.dp))
            if(item.hasKnownProgress) {
                Label(tr(item.done.bangla()+"/"+item.total.bangla()+" ক্লাস সম্পন্ন",
                    item.done.toString()+"/"+item.total+" lessons completed"),13,FontWeight.Medium,
                    Color(0xFFD5EEE2),Modifier.fillMaxWidth(.69f))
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth(.6f).height(6.dp).clip(CircleShape).background(Color.White.copy(.22f))) {
                    Box(Modifier.fillMaxWidth(item.done.toFloat()/item.total).fillMaxHeight().background(Gold))
                }
            } else {
                Label(tr("অগ্রগতির তথ্য পাওয়া যায়নি","Progress unavailable"),13,FontWeight.Medium,
                    Color(0xFFD5EEE2),Modifier.fillMaxWidth(.69f))
            }
            Spacer(Modifier.height(27.dp))
            if(item.lastStudy.isNotBlank()) {
                Label(tr("সর্বশেষ পড়েছেন · ","Last studied · ")+item.lastStudy,12,color=Color(0xFFD2EDE0),
                    modifier=Modifier.padding(bottom=8.dp))
            }
            if(item.next.isNotBlank()) {
                Label(tr("পরের ক্লাস","Up next"),12,FontWeight.SemiBold,Gold)
                Label(item.next,16,FontWeight.SemiBold,Color.White,Modifier.padding(top=5.dp,bottom=13.dp),2)
            }
            if(item.resume.isNotEmpty()) Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier
                .background(Gold,CircleShape).padding(horizontal=16.dp,vertical=11.dp)) {
                Mark(Glyph.PLAY,Forest,18,true)
                Spacer(Modifier.width(7.dp))
                Label(tr("ক্লাস চালিয়ে যান","Continue learning"),15,FontWeight.Bold,Forest)
            } else Label(tr("পরের ক্লাসের তথ্য পাওয়া যায়নি। হোম থেকে হালনাগাদ করুন।",
                "Next lesson unavailable. Refresh from Home to check again."),14,FontWeight.Medium,Color(0xFFD5EEE2))
        }
    }
}
