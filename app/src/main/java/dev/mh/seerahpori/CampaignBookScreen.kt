package dev.mh.seerahpori

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** The website's informational modal as a native pane. There is deliberately no URL/open callback here. */
@Composable
internal fun CampaignBookScreen(identity:String,load:()->CampaignInfo,close:()->Unit) {
    var revision by remember(identity) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
            IconAction(Glyph.BACK,tr("ক্যাম্পেইনে ফিরুন","Back to campaign"),onClick=close)
            Label(tr("ই-বুকের পরিচিতি","About this e-book"),21,FontWeight.Bold,modifier=Modifier.weight(1f))
            IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh")) { revision++ }
        }
        key(identity,revision) {
            // Re-read the campaign at open/refresh/recreation. Never substitute a similarly named
            // bookstore item or continue to display the previous dialog after its control disappears.
            Online(PublicCampaign.URL,{}, { load() }) { current ->
                val book=current.bookDetails.values.singleOrNull { it.identity==identity }
                if(book==null) SummaryCard(tr("এই বইয়ের বিস্তারিত এখন যাচাই করা যায়নি।","This book’s details could not be verified."),
                    modifier=Modifier.padding(16.dp).testTag("campaign-book-unavailable"))
                else BookEditorial(book)
            }
        }
    }
}

@Composable
private fun BookEditorial(book:CampaignBook) {
    LazyColumn(Modifier.fillMaxSize().testTag("campaign-book-detail"),contentPadding=PaddingValues(18.dp,8.dp,18.dp,24.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item {
            Label(book.title,23,FontWeight.Bold,modifier=Modifier.testTag("campaign-book-title"))
            if(book.subtitle.isNotEmpty()) Label(book.subtitle,16,color=Muted)
        }
        item {
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                if(book.author.isNotEmpty()) Label(tr("লেখক: ","Author: ")+book.author,15,modifier=Modifier.testTag("campaign-book-author"))
                if(book.translator.isNotEmpty()) Label(tr("অনুবাদক: ","Translator: ")+book.translator,15)
                if(book.editor.isNotEmpty()) Label(tr("সম্পাদক: ","Editor: ")+book.editor,15)
                if(book.pages!=null) Label(tr(book.pages.bangla()+" পৃষ্ঠা",book.pages.toString()+" pages"),14,modifier=Modifier.testTag("campaign-book-pages"))
                if(book.language.isNotEmpty()) Label(tr("ভাষা: ","Language: ")+book.language,14,modifier=Modifier.testTag("campaign-book-language"))
                if(book.publisher.isNotEmpty()) Label(tr("প্রকাশনী: ","Publisher: ")+book.publisher,14,modifier=Modifier.testTag("campaign-book-publisher"))
            }
        }
        if(book.description.isNotBlank()) item { SummaryCard(tr("বইটি সম্পর্কে","About the book"),book.description) }
        if(book.highlights.isNotEmpty()) {
            item { Label(tr("বইটিতে যা পাবেন","Highlights"),18,FontWeight.Bold,Pine) }
            items(book.highlights) { Label(it,15) }
        }
        if(book.contents.isNotEmpty()) {
            item { HorizontalDivider(color=Line);Label(tr("সূচিপত্র","Table of contents"),18,FontWeight.Bold,Pine) }
            itemsIndexed(book.contents) { index,title ->
                Label(tr((index+1).bangla(),(index+1).toString())+". "+title,15)
            }
        }
        if(book.authorBio.isNotEmpty()) item { SummaryCard(tr("লেখক পরিচিতি","About the author"),book.authorBio) }
        item { Label(tr("এটি ক্যাম্পেইনে প্রকাশিত বইয়ের পরিচিতি। এখান থেকে বই পড়া বা কেনা যায় না।",
            "This is the campaign’s published description, not a book reader or checkout."),13,color=Muted) }
    }
}
