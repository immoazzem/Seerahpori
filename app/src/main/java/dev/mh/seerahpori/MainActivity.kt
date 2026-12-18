package dev.mh.seerahpori

import android.content.Intent
import android.os.Bundle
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private lateinit var store: StudyStore
    private var english by mutableStateOf(false)
    private var saved by mutableStateOf<List<Page>>(emptyList())
    private var recent by mutableStateOf<Page?>(null)
    private var clearing by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = StudyStore(this)
        english = store.english
        setContent {
            StudyTheme(english) {
                Shell(saved, recent, clearing, ::open, {
                    english = !english
                    store.english = english
                }, { page, remove ->
                    if (remove) store.remove(page.link) else store.save(page)
                    refresh()
                }, ::clearSession)
            }
        }
    }
    private fun open(url: String) {
        if (Site.trusted(url) && !clearing) {
            startActivity(Intent(this, ClassroomActivity::class.java).putExtra(ClassroomActivity.URL, url))
        }
    }
    override fun onResume() { super.onResume(); refresh() }
    private fun refresh() { saved = store.all(); recent = store.recent }
    private fun clearSession() {
        clearing = true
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
private fun Shell(saved: List<Page>, recent: Page?, clearing: Boolean, open: (String) -> Unit,
                  toggleLanguage: () -> Unit, change: (Page, Boolean) -> Unit, clear: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var detail by rememberSaveable { mutableIntStateOf(-1) }
    var edit by remember { mutableStateOf<Page?>(null) }
    val homeScroll = rememberLazyListState()
    BackHandler(enabled = detail >= 0 || tab != 0) {
        if (detail >= 0) detail = -1 else tab = 0
    }
    Surface(Modifier.fillMaxSize(), color = Backdrop) {
        Column(Modifier.safeDrawingPadding().fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).widthIn(max = 640.dp).fillMaxWidth()) {
                when {
                    detail >= 0 -> CoursePage(detail, saved, { detail = -1 }, open, { edit = it })
                    tab == 0 -> Home(homeScroll, recent, open, toggleLanguage) { detail = it }
                    tab == 1 -> SavedPage(saved, open, { edit = it }) { tab = 0 }
                    else -> Settings(clearing, toggleLanguage, open, clear)
                }
            }
            if (detail < 0) BottomBar(tab) { tab = it }
        }
        edit?.let { page ->
            EditPage(page, saved.any { it.link == page.link }, { edit = null }) { updated, remove ->
                change(updated, remove)
                edit = null
            }
        }
    }
}

@Composable
private fun BottomBar(selectedTab: Int, select: (Int) -> Unit) {
    val names = listOf(tr("হোম","Home"), tr("সংরক্ষিত","Saved"), tr("সেটিংস","Settings"))
    val icons = listOf(Glyph.HOME, Glyph.SAVE, Glyph.GEAR)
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
private fun Home(scroll: LazyListState, recent: Page?, open: (String) -> Unit, toggle: () -> Unit, detail: (Int) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(),state = scroll,contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)) {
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
            DashboardCard { open(Site.DASHBOARD) }
            if (recent != null) {
                Spacer(Modifier.height(14.dp))
                RowItem(Glyph.HISTORY, tr("সর্বশেষ খোলা পাতা","Last opened"), localizedTitle(recent.link,Lang.current) ?: recent.title) {
                    open(recent.link)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Label(tr("কোর্সসমূহ","Explore courses"),21,FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { open(Site.CATALOG) },contentPadding = PaddingValues(horizontal = 3.dp)) {
                    Label(tr("সব দেখুন","See all"),14,FontWeight.SemiBold,Pine)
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
                listOf(Glyph.QUIZ to tr("কুইজ","Quiz"), Glyph.BOOK to tr("বই","Books")).forEachIndexed { i,pair ->
                    Row(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Soft)
                        .clickable { open(if (i == 0) Site.QUIZ else Site.BOOKS) }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Mark(pair.first, Pine,21)
                        Spacer(Modifier.width(10.dp))
                        Label(pair.second,15,FontWeight.SemiBold,Pine)
                    }
                }
            }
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
            Label(tr("কেনা কোর্সের ক্লাস শুরু করুন","Open your enrolled lessons"),14,FontWeight.Medium,Color(0xFFD2EDE0))
            Spacer(Modifier.height(19.dp))
            Row(Modifier.clip(CircleShape).background(Gold).padding(horizontal = 15.dp,vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Label(tr("ড্যাশবোর্ড","Dashboard"),15,FontWeight.Bold,Color(0xFF193F34))
                Spacer(Modifier.width(10.dp))
                Mark(Glyph.GO, Forest,18)
            }
        }
    }
}
