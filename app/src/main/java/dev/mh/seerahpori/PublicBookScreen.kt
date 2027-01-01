package dev.mh.seerahpori

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val catalogInsets=PaddingValues(start=18.dp,end=18.dp,top=8.dp,bottom=24.dp)
private val catalogSpacing=Arrangement.spacedBy(12.dp)

/** Native read-only browse/detail screens. No checkout or entitlement data is fetched here. */
@Composable
internal fun PublicBookCatalog(close:()->Unit,openPage:(String)->Unit,
    loadList:(String)->PublicBookShelf = {PublicBooks.shelf(PublicBooks.fetch(it))},
    loadDetail:(String)->PublicBookDetail = {PublicBooks.detail(it,PublicBooks.fetch(it))},
    fromBundle:String?=null) {
    var query by rememberSaveable { mutableStateOf("") }
    val entry=fromBundle?.takeIf { PublicBookRoutes.detail(it)==it }
    var trail by rememberSaveable(entry) { mutableStateOf(ArrayList(listOfNotNull(entry))) }
    val selected=trail.lastOrNull().orEmpty()
    val states=rememberSaveableStateHolder()
    val pageKey="detail:${trail.size}:$selected"
    var shelfRefresh by remember { mutableIntStateOf(0) }
    var detailRefresh by remember { mutableIntStateOf(0) }
    val up:()->Unit={
        if(trail.isEmpty() || (entry!=null && trail.size==1)) close() else {
            states.removeState(pageKey)
            trail=ArrayList(trail.dropLast(1))
            detailRefresh=0
        }
    }
    val fallback:(@Composable ()->Unit)?=if(entry!=null && PublicBookRoutes.detail(selected)==selected) {
        { TextButton(onClick={openPage(selected)},modifier=Modifier.testTag("bundle-official-fallback")) {
            Label(tr("অফিসিয়াল বইয়ের পাতা খুলুন ↗","Open official book page ↗"),14,color=Pine)
        } }
    } else null
    BackHandler(selected.isNotEmpty(),onBack=up)
    Column(Modifier.fillMaxSize().testTag("public-book-catalog")) {
        Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
            IconAction(Glyph.BACK,tr("ফিরুন","Back"),onClick=up)
            Label(if(selected.isBlank()) tr("বইয়ের তালিকা","Book catalog") else tr("বইয়ের তথ্য","Book details"),
                23,FontWeight.Bold,modifier=Modifier.weight(1f).padding(start=2.dp))
            IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh")) {
                // An entry opened from a bundle may have appeared or disappeared from
                // the public shelf since the last check. Revalidate both layers on refresh.
                if(selected.isBlank() || entry!=null) shelfRefresh++ else detailRefresh++
            }
        }
        key(shelfRefresh) {
            Online(Site.BOOKS,{},loadList,errorAction=fallback) { shelf ->
                val books=shelf.books
                if(selected.isBlank()) {
                    states.SaveableStateProvider("catalog") {
                        PublicBookList(shelf,query,{query=it}) { trail=arrayListOf(it); detailRefresh=0 }
                    }
                } else if(books.none{it.url==selected}) {
                    SummaryCard(tr("বইটি আর তালিকায় নেই","This book is no longer listed")) {
                        fallback?.invoke()
                        Action(tr("ফিরুন","Back"),onClick=up)
                    }
                } else key(selected,detailRefresh) {
                    Online(selected,{},loadDetail,errorAction=fallback) { book ->
                        if(book.url==selected) states.SaveableStateProvider(pageKey) {
                            PublicCatalogBookDetails(book,allowFreePreview=true,listed={target->books.any { it.url==target }},openRelated={target->
                                if(PublicBookRoutes.detail(target)==target && book.related?.books?.any { it.url==target }==true &&
                                    books.any { it.url==target }) {
                                    trail=ArrayList(trail+target); detailRefresh=0
                                }
                            }) { openPage(selected) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PublicBookList(shelf:PublicBookShelf,query:String,filter:(String)->Unit,select:(String)->Unit) {
    val results=PublicBooks.search(shelf.books,query)
    val scroll=key(query) { rememberLazyListState() }
    LazyColumn(Modifier.fillMaxSize().testTag("public-book-list"),state=scroll,
        contentPadding=catalogInsets,verticalArrangement=catalogSpacing) {
        item {
            Label(tr("সবার জন্য বইয়ের তালিকা","Public bookstore"),18,FontWeight.Bold,Pine)
            Label(tr("এই তালিকাটি আপনার নিজের বইয়ের তালিকা নয়।","This is the public catalog, not your owned library."),
                13,color=Muted)
            shelf.intro?.let { note ->
                Label(tr("বইয়ের ধরন ও সরবরাহ সম্পর্কে","About book formats and delivery"),15,FontWeight.SemiBold,Pine)
                Label(note,14)
                Label(tr("কোন বই কোন সংস্করণে পাওয়া যায়, তা বইটির পাশে দেখুন।",
                    "Check each listing for its available formats."),13,color=Muted)
            }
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
internal fun PublicBookDetails(book:PublicBookDetail,listed:(String)->Boolean={false},openRelated:((String)->Unit)?=null,
    openPage:()->Unit) = PublicCatalogBookDetails(book,listed,openRelated,false,openPage)

@Composable
private fun PublicCatalogBookDetails(book:PublicBookDetail,listed:(String)->Boolean,openRelated:((String)->Unit)?,
    allowFreePreview:Boolean,openPage:()->Unit) {
    var showFree by remember(book) { mutableStateOf(false) }
    if(showFree && allowFreePreview && book.prices.count { it.freeSummary }==1) FreeBookSummaryDialog(book) { showFree=false }
    val more=book.contentsDisclosure
    // Navigation may restore this exact visit. A different book, rows or source default starts fresh.
    var expanded by key(book.url,book.contents,more) { rememberSaveable { mutableStateOf(more?.initiallyOpen==true) } }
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
                if(price.savings.isNotBlank()) Label(price.savings,14,FontWeight.SemiBold,Pine)
                if(price.couponPrompt) {
                    Label(tr("বইয়ের সাইটে এই সংস্করণের জন্য কুপন কোড দেওয়ার সুযোগ দেখানো হয়েছে।",
                        "The bookstore shows a coupon-code option for this edition."),14,color=Muted)
                }
                if(allowFreePreview && price.freeSummary && book.prices.count { it.freeSummary }==1) {
                    TextButton(onClick={showFree=true},modifier=Modifier.testTag("free-book-summary")) {
                        Label(tr("বিনামূল্যের ই-বুকের মূল্যবিবরণী দেখুন","Review free e-book price breakdown"),14,color=Pine)
                    }
                }
                if(price.accessNote.isNotBlank()) {
                    Label(tr("এই সংস্করণ সম্পর্কে সাইটে বলা হয়েছে","What the bookstore says about this format"),13,FontWeight.SemiBold)
                    Label(price.accessNote,14)
                }
            }
        }
        items(book.offerNotices) { notice ->
            SummaryCard(tr("বইয়ের পাতায় প্রকাশিত তথ্য","Information published on the book page")) {
                if(notice.formats.isNotEmpty()) Label(notice.formats.joinToString(" · "),13,color=Muted)
                notice.lines.forEach { Label(it,14) }
            }
        }
        item {
            SummaryCard(tr("অফিসিয়াল বইয়ের পাতা","Official book page"),
                tr("দাম ও শর্ত সাইটে যাচাই করুন। এখানে বইটির তথ্য দেখানো হচ্ছে, আপনার অ্যাকাউন্টে বইটি আছে কি না তা নয়।","Confirm the terms and current price on the official site. This listing does not verify access on your account.")) {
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
            item(key="book-contents-heading") { Label(tr("প্রকাশিত সূচিপত্র","Published table of contents"),18,FontWeight.Bold) }
            itemsIndexed(book.contents,key={i,_->"book-contents-first:"+i}) { i,name -> PublicChapterLabel(i+1,name) }
            if(more!=null) {
                item(key="book-contents-toggle") {
                    val status=if(expanded) tr("খোলা","Expanded") else tr("বন্ধ","Collapsed")
                    TextButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth().testTag("book-contents-toggle")
                        .semantics { stateDescription=status }) {
                        Label(if(expanded) tr("বাকি অধ্যায়গুলো গুটিয়ে নিন","Hide additional chapters") else more.label,14,color=Pine)
                    }
                }
                if(expanded) itemsIndexed(more.rows,key={i,_->"book-contents-more:"+i}) { i,name ->
                    PublicChapterLabel(book.contents.size+i+1,name)
                }
            }
        }
        // An owned-shelf offer reuses the editorial view, not the public catalog's verified navigation.
        val shelf=book.related
        if(openRelated!=null && shelf!=null) {
            item(key="related-heading") { Label(shelf.heading,18,FontWeight.Bold) }
            items(shelf.books,key={"related:"+it.url}) { card ->
                val available=listed(card.url)
                Surface(onClick={openRelated(card.url)},enabled=available,modifier=Modifier.fillMaxWidth(),
                    shape=RoundedCornerShape(16.dp),color=Paper,border=BorderStroke(1.dp,Line)) {
                    Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Label(card.title,16,FontWeight.SemiBold)
                        if(card.author.isNotBlank()) Label(card.author,14,color=Muted)
                        if(card.price.isNotBlank()) Label(card.price,15,FontWeight.Bold,Pine)
                        if(card.original.isNotBlank()) Label(tr("আগের মূল্য · ","Previous price · ")+card.original,13,color=Muted)
                        if(card.discount.isNotBlank()) Label(card.discount,13,color=Pine)
                        if(!available) Label(tr("বইটি এখন তালিকায় নেই","Not in the current catalog"),13,color=Muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun PublicChapterLabel(number:Int,name:String) {
    Label(tr(number.bangla(),number.toString())+". "+name,14,modifier=Modifier.fillMaxWidth()
        .background(Paper,RoundedCornerShape(12.dp)).padding(12.dp))
}
