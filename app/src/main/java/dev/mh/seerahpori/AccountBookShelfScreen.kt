package dev.mh.seerahpori

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Learner-owned reader controls are separate from anonymous product metadata. */
@Composable
internal fun AccountBookShelfList(shelf:AccountBookShelf,query:String,filter:(String)->Unit,
    read:(StudyBook)->Unit,officialRead:(StudyBook)->Unit,openPublic:(String)->Unit,openOfficialShelf:()->Unit,
    loadPublicDetail:(String)->PublicBookDetail = { PublicBooks.detail(it,PublicBooks.fetch(it)) }) {
    var section by remember(shelf) { mutableIntStateOf(0) }
    var selected by remember(shelf) { mutableStateOf<String?>(null) }
    val offer=shelf.free.items.plus(shelf.more.items).firstOrNull { it.url==selected }
    BackHandler(offer!=null) { selected=null }
    if(offer!=null) {
        Column(Modifier.fillMaxSize().testTag("account-public-book-detail")) {
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically) {
                IconAction(Glyph.BACK,tr("ফিরুন","Back to my books")) {selected=null}
                Label(tr("বইয়ের তথ্য","Public book details"),20,FontWeight.Bold,modifier=Modifier.weight(1f))
            }
            Online(offer.url,{},loadPublicDetail) { book ->
                if(book.url==offer.url && PublicBookRoutes.detail(book.url)==book.url)
                    PublicBookDetails(book) {openPublic(book.url)}
            }
        }
        return
    }

    val state=rememberLazyListState()
    LaunchedEffect(query,section) { state.scrollToItem(0) }
    val labels=listOf(tr("ই-বুক","Owned e-books"),tr("ফ্রি বই","Free offers"),
        tr("ছাপা বই","Printed orders"),tr("আরও বই","More books"))
    LazyColumn(Modifier.fillMaxSize().testTag("book-list"),state=state,
        contentPadding=PaddingValues(18.dp,8.dp,18.dp,24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            LazyRow(horizontalArrangement=Arrangement.spacedBy(7.dp),modifier=Modifier.testTag("account-book-tabs")) {
                itemsIndexed(labels) {index,label ->
                    FilterChip(selected=section==index,onClick={section=index},label={Label(label,13,FontWeight.SemiBold,Pine)})
                }
            }
        }
        when(section) {
            0 -> {
                val results=shelf.owned.filter { (it.title+" "+it.author+" "+it.via).contains(query.trim(),true) }
                item {
                    Label(tr(shelf.owned.size.bangla()+"টি ই-বুক",shelf.owned.size.toString()+" e-books"),16,FontWeight.Bold,Pine)
                    if(shelf.owned.isNotEmpty()) OutlinedTextField(query,{filter(it.take(100))},singleLine=true,
                        shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth().testTag("book-search"),
                        placeholder={Label(tr("নাম, লেখক বা কোর্স","Search title, author or course"),14,color=Muted)})
                }
                if(results.isEmpty()) item { SummaryCard(if(query.isBlank())tr("এখনো কোনো বই নেই","No books yet")
                    else tr("বইটি পাওয়া যায়নি","No matching books")) }
                items(results,key={it.url}) { book ->
                    SummaryCard(book.title) {
                        if(book.author.isNotBlank()) Label(book.author,13,color=Muted)
                        if(book.via.isNotBlank()) Label(book.via,12,color=Pine)
                        Action(tr("পড়ুন","Read"),Modifier.fillMaxWidth(),onClick={read(book)})
                        TextButton(onClick={officialRead(book)}) {
                            Label(tr("অফিসিয়াল রিডারে খুলুন ↗","Open official reader ↗"),13,color=Pine)
                        }
                    }
                }
            }
            1,3 -> {
                val free=section==1
                val offers=if(free) shelf.free else shelf.more
                item {
                    Label(if(free) tr("সাইটে দেখানো ফ্রি অফার","Free offers listed by the site")
                        else tr("আরও বই","Additional books"),17,FontWeight.Bold,Pine)
                    Label(if(free) tr("এখানে কেবল প্রকাশিত তথ্য আছে। বই নেওয়া বা যোগ্যতা যাচাই হয় না।",
                        "These are offers, not owned books. Claims and eligibility are not confirmed here.")
                        else tr("এগুলো প্রকাশিত বইয়ের তথ্য। এখানে পড়ার অধিকার নিশ্চিত করা হয় না।",
                            "These are public listings, not reader entitlements."),13,color=Muted)
                }
                when(offers.state) {
                    AccountOfferState.Advertised -> items(offers.items,key={it.url}) { row ->
                        SummaryCard(row.title) {
                            if(row.subtitle.isNotBlank()) Label(row.subtitle,13,color=Muted)
                            if(row.price.isNotBlank()) Label(row.price,16,FontWeight.Bold,Pine)
                            TextButton(onClick={if(PublicBookRoutes.detail(row.url)==row.url) selected=row.url}) {
                                Label(tr("বইয়ের তথ্য দেখুন","View public details"),14,FontWeight.SemiBold,Pine)
                            }
                        }
                    }
                    AccountOfferState.NotReported -> item {
                        SummaryCard(tr("এই অংশটি এখন দেখানো হয়নি","This section is not currently reported"))
                    }
                    AccountOfferState.Unrecognized -> item {
                        SummaryCard(tr("এই অংশটি এখানে যাচাই করা যায়নি","This section could not be verified"))
                    }
                }
            }
            2 -> item {
                when(shelf.printed) {
                    PrintedOrderState.ExplicitEmpty -> SummaryCard(tr("ছাপা বইয়ের কোনো অর্ডার নেই","No printed orders"))
                    else -> SummaryCard(tr("অর্ডারের তথ্য এখানে যাচাই করা যায়নি","Printed-order details are not verified here"),
                        tr("বর্তমান তথ্য অফিসিয়াল বইয়ের পাতায় দেখুন।","Check the current status on the official My books page.")) {
                        Action(tr("অফিসিয়াল বইয়ের পাতা ↗","Open official My books ↗"),Modifier.fillMaxWidth(),onClick=openOfficialShelf)
                    }
                }
            }
        }
    }
}
