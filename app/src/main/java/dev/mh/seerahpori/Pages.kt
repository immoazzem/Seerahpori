package dev.mh.seerahpori

import android.widget.Toast
import kotlinx.coroutines.launch

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun CoursePage(index: Int, saved: List<Page>, accountState: LibraryState, close: () -> Unit, open: (String) -> Unit, edit: (Page) -> Unit) {
    val course = courses[index]
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp,vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconAction(Glyph.BACK,tr("ফিরুন","Back"), onClick = close)
            Label(tr("কোর্স পরিচিতি","Course guide"),18,FontWeight.SemiBold,modifier = Modifier.weight(1f))
            TextButton(onClick = { open(course.url) }) {
                Label(tr("বিস্তারিত","Details"),14,FontWeight.SemiBold,Pine)
                Spacer(Modifier.width(6.dp))
                Mark(Glyph.NEXT,Pine,17)
            }
        }
        LazyColumn(Modifier.fillMaxSize(),contentPadding = PaddingValues(horizontal = 20.dp,vertical = 10.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Cover(index,90)
                    Column(Modifier.weight(1f).padding(start = 18.dp)) {
                        Label(tr(course.bn,course.en),22,FontWeight.Bold)
                        Spacer(Modifier.height(7.dp))
                        Label(tr("বাংলায় ভিডিও ক্লাস","Video lessons in Bangla"),14,FontWeight.Medium,Muted)
                    }
                }
                Spacer(Modifier.height(20.dp))
                Action(tr("আমার কোর্স খুলুন","Open my courses"),Modifier.fillMaxWidth()) { open(Student.MINE) }
                if (accountState == LibraryState.SignedOut) {
                    Spacer(Modifier.height(9.dp))
                    Label(tr("কোর্স কেনা থাকলে লগইন করে সব ক্লাস দেখুন।",
                        "Sign in to see all the lessons in your course."),14,color = Muted)
                }
                Spacer(Modifier.height(25.dp))
                Label(tr("ফ্রি ক্লাস","Free lessons"),20,FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
            }
            itemsIndexed(course.samples, key = { _, s -> s.id }) { i, s ->
                val url = course.preview(s)
                val page = saved.find { it.link == url }
                val name = tr(s.bn,s.en)
                Row(Modifier.fillMaxWidth().padding(bottom = 9.dp).clip(RoundedCornerShape(18.dp))
                    .background(Paper).border(1.dp,Line,RoundedCornerShape(18.dp)),verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).testTag("lesson-$i").clickable { open(url) }
                        .padding(start = 14.dp, top = 14.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).background(Soft,CircleShape),contentAlignment = Alignment.Center) {
                            Mark(Glyph.PLAY,Pine,21,true)
                        }
                        Spacer(Modifier.width(13.dp))
                        Column {
                            Label(tr("ক্লাস "+s.number.bengaliDigits(),"Lesson "+s.number),12,FontWeight.Medium,Muted)
                            Spacer(Modifier.height(2.dp))
                            Label(name,16,FontWeight.SemiBold)
                        }
                    }
                    IconAction(Glyph.SAVE, if (page == null) tr("সংরক্ষণ","Save") else tr("নোট সম্পাদনা","Edit note"),
                        if (page == null) Muted else Pine, page != null) {
                        edit(page ?: Page(url,name))
                    }
                }
            }
        }
    }
}

@Composable
fun RowItem(icon: Glyph, title: String, info: String? = null, action: () -> Unit) {
    Surface(onClick = action,modifier = Modifier.fillMaxWidth(),shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Line),color = Paper) {
        Row(Modifier.padding(horizontal = 16.dp,vertical = 17.dp),verticalAlignment = Alignment.CenterVertically) {
            Mark(icon,Pine)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Label(title,15,FontWeight.SemiBold)
                if (!info.isNullOrBlank()) Label(info,13,FontWeight.Medium,Muted,Modifier.padding(top = 3.dp),2)
            }
            Spacer(Modifier.width(10.dp))
            Mark(Glyph.NEXT,Muted,18)
        }
    }
}

@Composable
fun SavedPage(saved: List<Page>, open: (String) -> Unit, edit: (Page) -> Unit, explore: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Label(tr("সংরক্ষিত পাঠ","Saved lessons"),25,FontWeight.Bold)
            Label(tr("এই ফোনে সংরক্ষিত। লগআউটের পরেও দেখা যাবে।","Saved on this phone. Visible even after sign-out."),13,color=Muted)
        }
        if (saved.isEmpty()) item {
            Spacer(Modifier.height(46.dp))
            Column(Modifier.fillMaxWidth().background(Paper,RoundedCornerShape(25.dp)).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(56.dp).background(Soft,CircleShape),contentAlignment = Alignment.Center) { Mark(Glyph.SAVE,Pine,27) }
                Label(tr("পছন্দের পাঠগুলো রাখুন","Keep a lesson handy"),20,FontWeight.Bold)
                Label(tr("ক্লাসের পাশে বুকমার্ক চিহ্নে চাপ দিন। চাইলে নিজের নোটও লিখতে পারেন।",
                    "Tap the bookmark beside a lesson to save the page and add your own notes."),15,color = Muted)
                Action(tr("কোর্স দেখুন","Explore courses"), onClick = explore)
            }
        }
        items(saved, key = { it.link }) { page ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(Paper)
                .border(1.dp,Line,RoundedCornerShape(19.dp)).padding(15.dp)) {
                Label(page.title,17,FontWeight.SemiBold)
                if (page.note.isNotEmpty()) Label(page.note,15,color = Muted,modifier = Modifier.padding(top = 7.dp),lines = 5)
                Row(Modifier.fillMaxWidth().padding(top = 6.dp),verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { open(page.link) }) {
                        Mark(Glyph.PLAY,Pine,16,true)
                        Spacer(Modifier.width(6.dp))
                        Label(tr("পাঠ খুলুন","Open page"),14,FontWeight.SemiBold,Pine)
                    }
                    Spacer(Modifier.weight(1f))
                    IconAction(Glyph.EDIT,tr("নোট সম্পাদনা","Edit note")) { edit(page) }
                }
            }
        }
    }
}

@Composable
fun EditPage(page: Page, existing: Boolean, close: () -> Unit, commit: suspend (Page, Boolean) -> Unit) {
    var title by rememberSaveable(page.link) { mutableStateOf(page.title) }
    var note by rememberSaveable(page.link) { mutableStateOf(page.note) }
    var removing by rememberSaveable { mutableStateOf(false) }
    var pending by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    val context=LocalContext.current
    fun submit(item:Page,remove:Boolean) {
        if(pending) return
        pending=true
        scope.launch {
            try { commit(item,remove) }
            catch(_:BookmarkShelfWriteRefused) {
                Toast.makeText(context,tr("সংরক্ষিত নোট নিরাপদে বদলানো যাচ্ছে না। আগের নিশ্চিত তথ্য রাখা হয়েছে।","Saved notes could not be safely changed. Previous confirmed data is retained."),Toast.LENGTH_LONG).show()
            } finally { pending=false }
        }
    }
    val closeWhenReady:()->Unit={ if(!pending) close() }
    androidx.activity.compose.BackHandler {
        if(!pending) { if (removing) removing = false else close() }
    }
    Surface(Modifier.fillMaxSize(),color = Backdrop) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().background(Paper).padding(horizontal = 8.dp,vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconAction(Glyph.CLOSE,tr("বাতিল","Cancel"), onClick = closeWhenReady)
                Label(tr("পাঠ ও নোট","Bookmark and notes"),17,FontWeight.Bold,modifier = Modifier.weight(1f))
                Button(onClick = { submit(page.copy(title = title,note = note),false) },enabled = !pending && title.isNotBlank(),
                    contentPadding = PaddingValues(horizontal = 16.dp,vertical = 9.dp)) {
                    Label(if(pending) tr("সংরক্ষণ চলছে…","Saving…") else tr("সংরক্ষণ","Save"),14,FontWeight.Bold, MaterialTheme.colorScheme.onPrimary)
                }
            }
            HorizontalDivider(color = Line)
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Label(tr("শিরোনাম","Title"),15,FontWeight.SemiBold)
                OutlinedTextField(title,{ title = it.take(120) }, enabled=!pending,modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,shape = RoundedCornerShape(16.dp))
                Label(tr("নিজের নোট","Personal notes"),15,FontWeight.SemiBold)
                OutlinedTextField(note,{ note = it.take(5000) },enabled=!pending,
                    modifier = Modifier.fillMaxWidth().testTag("notes"),minLines = 7,maxLines = 12,
                    placeholder = { Label(tr("যা শিখলেন লিখে রাখুন…","What would you like to remember?"),15,color = Muted) },
                    shape = RoundedCornerShape(16.dp))
                Label(tr("শুধু এই ফোনে সংরক্ষিত থাকবে।","Saved on this device only."),13,color=Muted)
                if (existing) {
                    if (!removing) TextButton(onClick = { removing = true },enabled=!pending) {
                        Mark(Glyph.TRASH,MaterialTheme.colorScheme.error,18)
                        Spacer(Modifier.width(8.dp))
                        Label(tr("মুছে ফেলুন","Remove bookmark"),14,FontWeight.SemiBold,MaterialTheme.colorScheme.error)
                    } else {
                        Label(tr("এই পাতার নোটও মুছে যাবে।","This will also delete the note for this page."),15)
                        Row {
                            TextButton(onClick = { removing = false },enabled=!pending) { Label(tr("বাতিল","Cancel"),15,FontWeight.Medium,Muted) }
                            TextButton(onClick = { submit(page,true) },enabled=!pending) {
                                Label(tr("মুছুন","Delete"),15,FontWeight.Bold,MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Settings(accountState: LibraryState, clearing: Boolean, toggle: () -> Unit, open: (String) -> Unit, clear: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(),contentPadding = PaddingValues(20.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Label(tr("সেটিংস","Settings"),25,FontWeight.Bold) }
        item { RowItem(Glyph.GLOBE,tr("অ্যাপের ভাষা","App language"),tr("Switch to English","বাংলা ব্যবহার করুন"),toggle) }
        item {
            val hint = when (accountState) {
                LibraryState.Checking -> tr("অ্যাকাউন্টের অবস্থা দেখা হচ্ছে…","Checking account status…")
                LibraryState.Unavailable -> tr("অ্যাকাউন্টের অবস্থা জানা যায়নি","Couldn’t check account status")
                LibraryState.Ready -> tr("প্রোফাইল ও লগইন তথ্য","Profile and sign-in details")
                LibraryState.SignedOut -> tr("মোবাইল নম্বর বা ইমেইল দিয়ে লগইন করুন","Sign in with your phone or email")
            }
            RowItem(Glyph.LOCK,tr("আমার অ্যাকাউন্ট","My account"),hint) { open(StudyRoutes.PROFILE) }
        }
        item { RowItem(Glyph.EXIT,if (clearing) tr("মুছে ফেলা হচ্ছে…","Clearing…") else tr("সেশন মুছুন","Clear session"),
            tr("এই অ্যাপ থেকে লগআউট করুন","Sign out on this device")) { if (!clearing) confirm = true } }
        item { Spacer(Modifier.height(6.dp)); Label(tr("গোপনীয়তা","Privacy"),19,FontWeight.Bold) }
        item { Label(tr("এটি ব্যক্তিগত ব্যবহারের জন্য তৈরি অনানুষ্ঠানিক অ্যাপ। কোর্স ও পাঠের তালিকা ফোনে দেখানো হয়। সীরাহ পড়ির ফর্মে লগইন করুন। ভিডিও চালাতে Bunny Stream ব্যবহৃত হয়। বুকমার্ক ও নোট এই ফোনে থাকে এবং লগআউটের পরও দেখা যায়। ফ্রি ক্লাসের সময় ফোনে সংরক্ষিত থাকে। গোপনীয়তার জন্য ব্যক্তিগত ক্লাসের সময় শুধু বর্তমান অ্যাপ সেশনে থাকে। আবার লগইন করে কোর্সের চালিয়ে যান অপশন ব্যবহার করুন। অ্যান্ড্রয়েড প্লেয়ারে দেখা ক্লাস সাইটে সম্পন্ন হিসেবে নাও দেখাতে পারে।",
            "This is an unofficial study app for personal use. Course navigation runs on your phone. Seerahpori provides the sign-in form. Bunny Stream delivers videos. Bookmarks and notes stay on this phone and remain visible after sign-out. Public preview positions are saved on the device. For privacy, private lesson resume positions last only for the current app session; after signing in again, use the website-backed Continue action. Android playback may not update course completion on the site. Links marked ↗ open externally."),15,color = Muted) }
        item { RowItem(Glyph.LINK,tr("সীরাহ পড়ির গোপনীয়তা নীতি","Seerahpori privacy policy")) { open(Site.POLICY) } }
        item { RowItem(Glyph.BOOK,tr("ব্যবহারের শর্তাবলি","Terms of use")) { open(Site.TERMS) } }
        item { RowItem(Glyph.BOOK,tr("ফেরত নীতি","Refund policy")) { open(Site.REFUND) } }
        item { Label("Seerahpori Study  ·  0.4.0",13,FontWeight.Medium,Muted,Modifier.padding(vertical = 10.dp)) }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },containerColor = Paper,
        title = { Label(tr("সেশন মুছবেন?","Clear session?"),20,FontWeight.Bold) },
        text = { Label(tr("এই অ্যাপের লগইন, সর্বশেষ খোলা পাতা ও ভিডিওর সময় মুছে যাবে। সংরক্ষিত পাঠ এবং নোট এই ফোনে দেখা যাবে।",
            "This removes the app’s site data, last page and playback positions. Saved pages and notes will remain visible on this device.")) },
        confirmButton = { TextButton(onClick = { confirm = false; clear() }) { Label(tr("মুছুন","Clear"),15,FontWeight.Bold,Pine) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Label(tr("বাতিল","Cancel")) } })
}
