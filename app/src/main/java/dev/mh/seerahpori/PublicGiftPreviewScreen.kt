package dev.mh.seerahpori

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun PublicGiftPreviewPage(choice:PublicGiftChoice,back:()->Unit,
    read:(PublicGiftChoice)->GiftCardTemplate={PublicGiftCards.load(it)}) {
    var revision by remember(choice) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            val desc=tr("উপহারের তালিকায় ফিরুন","Back to gifts")
            IconButton(back,Modifier.testTag("gift-preview-back").semantics { contentDescription=desc }) { Mark(Glyph.BACK,Pine) }
            Label(tr("উপহারের কার্ড","Gift card preview"),21,FontWeight.Bold,modifier=Modifier.weight(1f))
            IconAction(Glyph.REFRESH,tr("উপহারের তথ্য হালনাগাদ করুন","Refresh gift preview")) { revision++ }
        }
        key(choice,revision) {
            Online(choice.slug,{}, {read(choice).also {require(it.choice==choice)}}) { page -> GreetingCardEditor(page) }
        }
    }
}

@Composable
private fun GreetingCardEditor(page:GiftCardTemplate) {
    // An unsent personal message must not enter saved instance state, preferences, logs or a network request.
    var message by remember(page) { mutableStateOf("") }
    fun localNumber(n:Int,en:Boolean)=if(en) n.toString() else n.toString().map { '০'+(it-'0') }.joinToString("")
    val en=Lang.current
    LazyColumn(Modifier.fillMaxSize().testTag("gift-preview-body"),contentPadding=PaddingValues(18.dp,10.dp,18.dp,22.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            Label(tr("এই ফোনেই কার্ডের নমুনা দেখুন। বার্তাটি পাঠানো বা সংরক্ষণ করা হয় না।",
                "Preview on this phone only. Your greeting isn’t sent or saved."),14,color=Muted)
        }
        item {
            OutlinedTextField(message,{message=PublicGiftCards.limit(it,page.limit,message)},
                label={Label(tr("শুভেচ্ছা বার্তা (ঐচ্ছিক)","Greeting (optional)"))},
                modifier=Modifier.fillMaxWidth().testTag("gift-preview-editor"),minLines=2,maxLines=4)
            Label(localNumber(message.length,en)+"/"+localNumber(page.limit,en),13,color=Muted,
                modifier=Modifier.testTag("gift-preview-count"))
        }
        item {
            SummaryCard(tr("প্রাপক যেভাবে দেখবেন","Recipient’s preview")) {
                Label(page.salutation,15);Label(page.from,17,FontWeight.SemiBold)
                Label(message.trim().ifEmpty {page.placeholder},15,color=if(message.isBlank()) Muted else Ink,
                    modifier=Modifier.testTag("gift-preview-message"))
                Label(page.kind,13,color=Muted);Label(page.choice.title,18,FontWeight.Bold,modifier=Modifier.testTag("gift-preview-title"))
                Label(tr("প্রকাশিত উপহার মূল্য","Published gift price"),13,color=Muted)
                Label(page.choice.price,19,FontWeight.Bold,Pine,modifier=Modifier.testTag("gift-preview-price"))
                if(page.choice.previous.isNotEmpty()) Label(tr("আগের মূল্য · ","Previous price · ")+page.choice.previous,13,color=Muted)
            }
        }
        item { Label(tr("এখানে প্রাপকের তথ্য, পেমেন্ট বা উপহার পাঠানোর ব্যবস্থা নেই।",
            "No recipient details, payment or gift delivery here."),14,color=Muted) }
    }
}
