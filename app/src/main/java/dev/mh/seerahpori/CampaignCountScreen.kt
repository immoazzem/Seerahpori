package dev.mh.seerahpori

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun CampaignCountPage(choice:CampaignChoice,back:()->Unit,read:()->CountPreview) {
    var generation by remember(choice) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            IconAction(Glyph.BACK,tr("ফিরুন","Back"),onClick=back)
            Label(tr("স্কলারশিপের অংশ","Scholarship shares"),21,FontWeight.Bold,modifier=Modifier.weight(1f))
            IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh")) { generation++ }
        }
        key(choice,generation) {
            Online(choice.url,{}, {read().also { require(it.choice==choice) }}) { plan ->
                // A re-read, including after recreation, must start with the verified initial selection.
                var count by remember(plan) { mutableIntStateOf(1) }
                var expanded by remember(plan) { mutableIntStateOf(plan.faq?.initiallyOpen?:-1) }
                val en=Lang.current
                val fmt=remember(en) { NumberFormat.getIntegerInstance(if(en) Locale.US else Locale.forLanguageTag("bn-BD")) }
                fun taka(n:Long)="৳"+fmt.format(n)
                LazyColumn(Modifier.fillMaxSize().testTag("campaign-preview"),contentPadding=PaddingValues(18.dp),
                    verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    item { SummaryCard(choice.title) {
                        Label(tr("প্রতি শিক্ষার্থীর জন্য আপনার অংশ: ","Your share per learner: ")+taka(choice.donor),16)
                        Label(tr("প্রতি শিক্ষার্থীর জন্য সীরাহ পড়ির অংশ: ","Publisher share per learner: ")+taka(choice.publisher),16)
                        plan.cost?.let { cost->
                            Label(tr("একজনের স্কলারশিপের হিসাব","Cost for one learner"),16,FontWeight.Bold)
                            Label(tr("কোর্সের নিয়মিত মূল্য: ","Regular course price: ")+taka(cost.regular),15,modifier=Modifier.testTag("campaign-regular-cost"))
                            Label(tr("স্কলারশিপের খরচ: ","Scholarship cost: ")+taka(cost.scholarship),15,modifier=Modifier.testTag("campaign-scholarship-cost"))
                            Label(tr("শিক্ষার্থীর অংশ: ","Learner pays: ")+taka(cost.learner),16,FontWeight.Bold,modifier=Modifier.testTag("campaign-learner-cost"))
                        }
                    } }
                    item { SummaryCard(tr("শিক্ষার্থীর সংখ্যা","Number of learners")) {
                        plan.counts.chunked(3).forEach { row -> Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            row.forEach { n-> FilterChip(count==n,{count=n},modifier=Modifier.testTag("campaign-count-"+n),
                                label={Label(fmt.format(n))}) }
                        } }
                    } }
                    plan.totals(count)?.let { (donor,publisher) -> item { SummaryCard(tr("আনুমানিক মোট অংশ","Estimated shares")) {
                        Label(tr("আপনার অংশ: ","Your share: ")+taka(donor),17,FontWeight.Bold,modifier=Modifier.testTag("campaign-donor"))
                        Label(tr("সীরাহ পড়ির অংশ: ","Publisher share: ")+taka(publisher),16,modifier=Modifier.testTag("campaign-publisher"))
                    } } }
                    item { Label(tr("শুধু প্রকাশিত সংখ্যাগুলোর হিসাব। এগুলো সাধারণ কোর্স ফি নয়। এখানে টাকা পাঠানো বা আসন সংরক্ষণ হয় না।",
                        "Preview of the published presets only, not an ordinary course fee or a guaranteed charge. No payment or place is reserved."),14,color=Muted) }
                    plan.faq?.let { guide ->
                        item { SummaryCard(guide.title) {
                            Label(tr("প্রকাশকের সাধারণ উত্তর; ব্যক্তিগত যোগ্যতা যাচাই নয়।",
                                "Publisher's public answers; not an individual eligibility decision."),14,color=Muted)
                        } }
                        guide.entries.forEachIndexed { i,entry ->
                            item {
                                SummaryCard("") {
                                    TextButton(onClick={expanded=if(expanded==i) -1 else i},
                                        modifier=Modifier.fillMaxWidth().testTag("campaign-faq-question-"+i)) {
                                        Label(entry.question+(if(expanded==i) "  −" else "  +"),15)
                                    }
                                    if(expanded==i) Label(entry.answer,15,modifier=Modifier.testTag("campaign-faq-answer-"+i))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
