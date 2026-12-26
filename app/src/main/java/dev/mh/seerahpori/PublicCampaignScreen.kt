package dev.mh.seerahpori

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.view.ViewTreeObserver
import java.time.Duration
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
internal fun PublicCampaignPage(
    close:()->Unit,
    open:(String)->Unit,
    load:()->CampaignInfo = PublicCampaign::fetch,
) {
    var outline by rememberSaveable { mutableStateOf(false) }
    var guide by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val panes=rememberSaveableStateHolder()
    BackHandler(outline || guide || selected!=null) { if(selected!=null) selected=null else if(guide) guide=false else outline=false }
    if(guide) {
        CampaignGuideScreen(load) { guide=false }
        return
    }
    val identity=selected
    if(identity!=null) {
        CampaignBookScreen(identity,load) { selected=null }
        return
    }
    if(outline) {
        CampaignCurriculumScreen(load,{url->PublicCourseDetails.parse(url,PublicCourseDetails.fetch(url))},open,{outline=false})
        return
    }
    panes.SaveableStateProvider("campaign") { CampaignOfferPane(close,open,load,{outline=true},{ selected=it.identity },{guide=true}) }
}

@Composable
private fun CampaignOfferPane(close:()->Unit,open:(String)->Unit,load:()->CampaignInfo,browse:()->Unit,selectBook:(CampaignBook)->Unit,guide:()->Unit) {
    var revision by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().testTag("campaign-page")) {
        Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
            IconAction(Glyph.BACK,tr("ফিরুন","Back"),onClick=close)
            Label(tr("কোর্সের অফার","Course campaign"),22,FontWeight.Bold,modifier=Modifier.weight(1f))
            IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh")) { revision++ }
        }
        TextButton(onClick={open(PublicCampaign.URL)},modifier=Modifier.align(Alignment.End).testTag("campaign-official")) {
            Label(tr("অফিসিয়াল ক্যাম্পেইন দেখুন ↗","View official campaign ↗"),13,color=Pine)
        }
        key(revision) { Online(PublicCampaign.URL,{}, { load() }) { info -> CampaignContent(info,open,browse,selectBook,guide,load) } }
    }
}

@Composable
private fun CampaignContent(data:CampaignInfo, open:(String)->Unit,browse:()->Unit,selectBook:(CampaignBook)->Unit,guide:()->Unit,load:()->CampaignInfo) {
    var showing by remember(data) { mutableStateOf(false) }
    val clip=data.heroClip
    if(showing && clip!=null) IntroductionPlayer(PublicCampaign.URL,{ load().heroClip?.takeIf { it.library==clip.library && it.id.equals(clip.id,true) } },open,{showing=false},campaign=true)
    var now by remember(data) { mutableStateOf(data.currentTime()) }
    val view=LocalView.current
    DisposableEffect(data,view) {
        val onFocus=ViewTreeObserver.OnWindowFocusChangeListener { focused -> if(focused) now=data.currentTime() }
        view.viewTreeObserver.addOnWindowFocusChangeListener(onFocus)
        onDispose { if(view.viewTreeObserver.isAlive) view.viewTreeObserver.removeOnWindowFocusChangeListener(onFocus) }
    }
    LaunchedEffect(data) {
        while(true) {
            now=data.currentTime()
            val end=data.deadline ?: break
            if(data.state(now)!=CampaignState.LISTED) break
            val wait=if(end.isAfter(now.plusSeconds(60))) 60_000L else Duration.between(now,end).toMillis().coerceAtLeast(1)
            delay(wait)
        }
    }
    val price=data.priceAt(now)
    val deadline=data.deadline
    val zone=ZoneId.systemDefault()
    val lang=Locale.forLanguageTag(if(Lang.current) "en" else "bn-BD")
    val formatted=deadline?.let { runCatching { DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm z",lang).withZone(zone).format(it) }.getOrNull() }
    LazyColumn(Modifier.fillMaxSize().testTag("campaign-list"),contentPadding=PaddingValues(18.dp,8.dp,18.dp,24.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item { SummaryCard(data.title,data.introduction) {
            if(data.features.isNotEmpty()) Label(data.features.joinToString("  ·  "),14,color=Pine)
        } }
        if(clip!=null) item { Action(tr("পরিচিতি ভিডিও দেখুন","View introduction video"),Modifier.fillMaxWidth().testTag("campaign-intro")) {showing=true} }
        item { SummaryCard(tr("ক্যাম্পেইনের প্রকাশিত শর্ত","Terms on this campaign")) {
            when(data.state(now)) {
                CampaignState.LISTED -> if(price!=null) {
                    Label(price.current,23,FontWeight.Bold,Pine,modifier=Modifier.testTag("campaign-live-price"))
                    if(price.previous.isNotBlank()) Label(tr("আগের মূল্য: ","Previous price: ")+price.previous,14)
                    if(price.savings.isNotBlank()) Label(price.savings,14)
                }
                CampaignState.EXPIRED -> Label(tr("প্রকাশিত সময়সীমা শেষ। এখনকার দাম অফিসিয়াল পৃষ্ঠায় যাচাই করুন।",
                    "The published deadline has passed. Check the official page for the current price."),15,modifier=Modifier.testTag("campaign-expired"))
                CampaignState.UNVERIFIED -> Label(tr("অফারের মেয়াদ বা দাম যাচাই করা যায়নি। বর্তমান শর্ত অফিসিয়াল পৃষ্ঠায় দেখুন।",
                    "The offer window or price could not be verified. Check current terms on the official page."),15,modifier=Modifier.testTag("campaign-unverified"))
            }
            if(formatted!=null) Label(tr("প্রকাশিত শেষ সময়: ","Published deadline: ")+formatted,14,color=Muted)
            Label(tr("এই তথ্য শুধু এই ক্যাম্পেইনের জন্য, আলাদা বান্ডেলের মূল্য বা আপনার চূড়ান্ত প্রদেয় নয়।",
                "These are this campaign’s terms, not the separate bundle price or a final checkout quote."),14,color=Muted)
            if(data.couponControl && price!=null) Label(tr("কুপন শুধু অফিসিয়াল পৃষ্ঠায় যাচাই করা যায়।",
                "Coupon codes can only be checked on the official page."),14)
        } }
        if(!data.guide.empty) item {
            Action(tr("কোর্স পরিচিতি ও প্রশ্নোত্তর","Course guide and FAQs"),
                Modifier.fillMaxWidth().testTag("campaign-guide-open"),onClick=guide)
        }
        if(data.curriculum.isNotEmpty()) item {
            Action(tr("কোর্সের পাঠ্যসূচি দেখুন","Browse course curriculum"),
                Modifier.fillMaxWidth().testTag("campaign-curriculum-open"),onClick=browse)
        }
        data.preview?.let { preview -> item {
            Action(tr("প্রকাশিত ফ্রি ক্লাস দেখুন","Open the advertised free lesson"),Modifier.fillMaxWidth().testTag("campaign-preview")) {
                open(preview)
            }
        } }
        if(data.books.isNotEmpty()) {
            item { SummaryCard(tr("ক্যাম্পেইনে উল্লেখিত ই-বুক","E-books described on this campaign"),
                tr("এই তালিকা থেকে বইয়ের মালিকানা বা প্রবেশাধিকার বোঝায় না।","This list does not establish ownership or access.")) }
            items(data.books) { title ->
                val book=data.bookDetails[title]
                if(book==null) Label(title,15,modifier=Modifier.padding(horizontal=8.dp,vertical=3.dp))
                else TextButton(onClick={selectBook(book)},modifier=Modifier.fillMaxWidth().testTag("campaign-book:"+title)) {
                    Label(title,15,FontWeight.Medium,modifier=Modifier.weight(1f))
                    Mark(Glyph.NEXT,Pine,18)
                }
            }
        }
    }
}

