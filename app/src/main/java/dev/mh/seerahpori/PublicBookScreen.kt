package dev.mh.seerahpori

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val catalogInsets=PaddingValues(start=18.dp,end=18.dp,top=8.dp,bottom=24.dp)
private val catalogSpacing=Arrangement.spacedBy(12.dp)

/** Native read-only browse/detail screens. No checkout or entitlement data is fetched here. */
@Composable
internal fun PublicBookCatalog(close:()->Unit,openPage:(String)->Unit,
    loadList:(String)->List<PublicBook> = {PublicBooks.list(PublicBooks.fetch(it))},
    loadDetail:(String)->PublicBookDetail = {PublicBooks.detail(it,PublicBooks.fetch(it))}) {
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf("") }
    var shelfRefresh by remember { mutableIntStateOf(0) }
    var detailRefresh by remember { mutableIntStateOf(0) }
    val up:()->Unit={if(selected.isNotEmpty()) selected="" else close()}
    BackHandler(selected.isNotEmpty(),onBack=up)
    Column(Modifier.fillMaxSize().testTag("public-book-catalog")) {
        Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
            IconAction(Glyph.BACK,tr("ফিরুন","Back"),onClick=up)
            Label(if(selected.isBlank()) tr("বইয়ের তালিকা","Book catalog") else tr("বইয়ের তথ্য","Book details"),
                23,FontWeight.Bold,modifier=Modifier.weight(1f).padding(start=2.dp))
            IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh")) {
                if(selected.isBlank()) shelfRefresh++ else detailRefresh++
            }
        }
        key(shelfRefresh) {
            Online(Site.BOOKS,{},loadList) { books ->
                if(selected.isBlank()) {
                    PublicBookList(books,query,{query=it}) { selected=it; detailRefresh=0 }
                } else if(books.none{it.url==selected}) {
                    SummaryCard(tr("বইটি আর তালিকায় নেই","This book is no longer listed")) {
                        Action(tr("তালিকায় ফিরুন","Return to catalog"),onClick=up)
                    }
                } else key(selected,detailRefresh) {
                    Online(selected,{},loadDetail) { book ->
                        PublicBookDetails(book) { if(PublicBookRoutes.detail(book.url)==book.url) openPage(book.url) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PublicBookList(books:List<PublicBook>,query:String,filter:(String)->Unit,select:(String)->Unit) {
    val results=PublicBooks.search(books,query)
    val scroll=rememberLazyListState()
    LaunchedEffect(query) { scroll.scrollToItem(0) }
    LazyColumn(Modifier.fillMaxSize().testTag("public-book-list"),state=scroll,
        contentPadding=catalogInsets,verticalArrangement=catalogSpacing) {
        item {
            Label(tr("সবার জন্য বইয়ের তালিকা","Public bookstore"),18,FontWeight.Bold,Pine)
            Label(tr("এই তালিকাটি আপনার নিজের বইয়ের তালিকা নয়।","This is the public catalog, not your owned library."),
                13,color=Muted)
            OutlinedTextField(query,{filter(it.take(100))},singleLine=true,shape=RoundedCornerShape(16.dp),
                modifier=Modifier.fillMaxWidth().testTag("public-book-search"),
                placeholder={Label(tr("নাম, উপশিরোনাম বা লেখক খুঁজুন","Search title, subtitle or author"),14,color=Muted)})
            Label(tr(results.size.bangla()+"টি বই",results.size.toString()+" books"),14,color=Muted)
        }
        if(results.isEmpty()) item { SummaryCard(tr("বইটি পাওয়া যায়নি","No matching books")) }
        items(results,key={it.url}) { book ->
            Surface(onClick={select(book.url)},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),
                color=Paper,border=BorderStroke(1.dp,Line)) {
                Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.width(48.dp).height(68.dp).background(Forest,RoundedCornerShape(8.dp)),
                        contentAlignment=Alignment.Center) { Mark(Glyph.BOOK,Gold,25) }
                    Column(Modifier.weight(1f).padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                        Label(book.title,16,FontWeight.SemiBold)
                        if(book.subtitle.isNotBlank()) Label(book.subtitle,14,color=Muted)
                        if(book.author.isNotBlank()) Label(book.author,13,color=Muted)
                        if(book.formats.isNotEmpty()) Label(book.formats.joinToString(" · "),12,color=Pine)
                        if(book.price.isNotBlank()) Label(book.price,16,FontWeight.Bold,Pine)
                        if(book.original.isNotBlank()) Label(tr("আগের মূল্য · ","Previous price · ")+book.original,12,color=Muted)
                        if(book.discount.isNotBlank()) Label(book.discount,12,FontWeight.Medium,Pine)
                    }
                    Mark(Glyph.NEXT,Muted,18)
                }
            }
        }
    }
}

@Composable
internal fun PublicBookDetails(book:PublicBookDetail,openPage:()->Unit) {
    LazyColumn(Modifier.fillMaxSize().testTag("public-book-detail"),
        contentPadding=catalogInsets,verticalArrangement=catalogSpacing) {
        item {
            SummaryCard(book.title) {
                if(book.subtitle.isNotBlank()) Label(book.subtitle,16,color=Pine)
                if(book.author.isNotBlank()) Label(tr("লেখক · ","Author · ")+book.author,14)
                if(book.publisher.isNotBlank()) Label(tr("প্রকাশনী · ","Publisher · ")+book.publisher,14)
                if(book.formats.isNotEmpty()) Label(book.formats.joinToString(" · "),14,color=Pine)
                if(book.info.isNotEmpty()) Label(book.info.joinToString(" · "),14,color=Muted)
            }
        }
        items(book.prices) { price ->
            SummaryCard(price.label.ifBlank{tr("মূল্য","Price")}) {
                Label(price.price,22,FontWeight.Bold,Pine)
                if(price.original.isNotBlank()) Label(tr("আগের মূল্য · ","Previous price · ")+price.original,13,color=Muted)
            }
        }
        item {
            SummaryCard(tr("অফিসিয়াল বইয়ের পাতা","Official book page"),
                tr("চূড়ান্ত মূল্য, প্রবেশাধিকার ও নেওয়ার নিয়ম সাইটে যাচাই করুন।","Confirm current prices, ownership and availability on the official site.")) {
                Action(tr("ওয়েবসাইটে বিস্তারিত দেখুন ↗","Open official book page ↗"),Modifier.fillMaxWidth(),onClick=openPage)
            }
        }
        items(book.sections,key={ "book-section-"+it.id }) { section ->
            SummaryCard(section.heading) {
                section.lines.forEach { line -> Label(line,14) }
                section.facts.forEach { fact ->
                    Column(Modifier.fillMaxWidth().padding(vertical=3.dp)) {
                        Label(fact.label,13,FontWeight.SemiBold,Pine)
                        Label(fact.value,15)
                    }
                }
            }
        }
        if(book.contents.isNotEmpty()) {
            item { Label(tr("প্রকাশিত সূচিপত্র","Published table of contents"),18,FontWeight.Bold) }
            itemsIndexed(book.contents) { i,heading ->
                Label(tr((i+1).bangla(),(i+1).toString())+". "+heading,14,modifier=Modifier.fillMaxWidth()
                    .background(Paper,RoundedCornerShape(12.dp)).padding(12.dp))
            }
        }
    }
}
