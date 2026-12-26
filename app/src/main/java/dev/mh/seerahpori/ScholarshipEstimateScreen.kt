package dev.mh.seerahpori

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun ScholarshipEstimatePage(offer:ScholarshipOffer,back:()->Unit,
    read:(ScholarshipOffer)->ScholarshipPlan={ScholarshipEstimator.load(it)}) {
    var generation by remember(offer) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            val desc=tr("বৃত্তির তালিকায় ফিরুন","Back to scholarships")
            IconButton(back,Modifier.testTag("sch-estimate-back").semantics { contentDescription=desc }) { Mark(Glyph.BACK,Pine) }
            Label(tr("স্কলারশিপের হিসাব","Scholarship estimate"),21,FontWeight.Bold,modifier=Modifier.weight(1f))
            IconAction(Glyph.REFRESH,tr("হিসাব হালনাগাদ করুন","Refresh estimate")) { generation++ }
        }
        key(offer,generation) {
            Online(offer.url,{}, { read(offer).also { require(it.offer==offer) } }) { plan ->
                EstimateControls(plan)
            }
        }
    }
}

@Composable
private fun EstimateControls(plan:ScholarshipPlan) {
    val en=Lang.current
    val format=remember(en) { NumberFormat.getIntegerInstance(if(en) Locale.US else Locale.forLanguageTag("bn-BD")) }
    fun n(value:Long)=format.format(value)
    fun taka(value:Long)="৳"+n(value)
    var amount by rememberSaveable { mutableStateOf(false) }
    var preset by rememberSaveable { mutableIntStateOf(plan.initial) }
    var custom by rememberSaveable { mutableStateOf("") }
    var budget by rememberSaveable { mutableStateOf("") }
    var rejected by rememberSaveable { mutableStateOf(false) }
    val input=if(amount) budget else if(preset==0) custom else preset.toString()
    val result=ScholarshipEstimator.quote(plan.offer.unit,amount,input)
    LazyColumn(Modifier.fillMaxSize().testTag("sch-estimate-body"),
        contentPadding=PaddingValues(18.dp,12.dp,18.dp,24.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item {
            SummaryCard(tr("প্রতি শিক্ষার্থীর খরচ","Cost per learner")) {
                Label(plan.offer.title,18,FontWeight.Bold,modifier=Modifier.testTag("sch-estimate-title"))
                Label(taka(plan.offer.unit),19,FontWeight.Bold,Pine,modifier=Modifier.testTag("sch-estimate-unit"))
                Label(tr("এটি শুধু হিসাব। এখানে কোনো নাম, ফোন নম্বর বা পেমেন্ট নেওয়া হয় না।",
                    "This is an estimate. No name, phone number or payment is collected here."),14,color=Muted)
            }
        }
        item {
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                FilterChip(!amount,{amount=false;rejected=false},modifier=Modifier.testTag("sch-estimate-mode-count"),label={ Label(tr("জন হিসেবে","By count")) })
                FilterChip(amount,{amount=true;rejected=false},modifier=Modifier.testTag("sch-estimate-mode-amount"),label={ Label(tr("টাকা হিসেবে","By amount")) })
            }
        }
        if(!amount) {
            item { Label(tr("কতজনকে দিতে চান?","How many learners?"),17,FontWeight.SemiBold) }
            item {
                Column {
                    plan.presets.chunked(3).forEach { row ->
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            row.forEach { count ->
                                FilterChip(preset==count,{preset=count;rejected=false},modifier=Modifier.testTag("sch-estimate-preset-"+count),
                                    label={Label(n(count.toLong())+tr(" জন",""))})
                            }
                        }
                    }
                    FilterChip(preset==0,{preset=0;rejected=false},modifier=Modifier.testTag("sch-estimate-custom"),
                        label={Label(tr("অন্য সংখ্যা","Other number"))})
                }
            }
        }
        if(amount || preset==0) item {
            OutlinedTextField(input, { edited ->
                val valid=edited.length<=18 && edited.all { it in '0'..'9' || it in '০'..'৯' }
                val digits=if(valid) edited else ""
                if(amount) budget=digits else custom=digits
                rejected=!valid
            },label={Label(if(amount) tr("বাজেট (টাকা)","Budget in taka") else tr("শিক্ষার্থীর সংখ্যা (১–৫০০)","Learners (1–500)"))},
                modifier=Modifier.fillMaxWidth().testTag("sch-estimate-input"),singleLine=true,
                isError=rejected || (input.isNotBlank() && result==null),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
        }
        if(result!=null) {
            item {
                SummaryCard(tr("আনুমানিক হিসাব","Estimated contribution")) {
                    EstimateRow(tr("শিক্ষার্থী","Learners"),n(result.learners.toLong()),"sch-estimate-people")
                    EstimateRow(tr("মোট","Total"),taka(result.total),"sch-estimate-total")
                    if(amount && result.unused>0) EstimateRow(tr("বাজেটের অবশিষ্ট","Unused budget"),taka(result.unused),"sch-estimate-unused")
                    if(amount && result.learners==0) Label(tr("একজন শিক্ষার্থীর জন্য ন্যূনতম ","The minimum for one learner is ")+taka(plan.offer.unit)+".",14,color=Muted)
                    if(amount && result.learners==500) Label(tr("এখানে সর্বোচ্চ ৫০০ জনের হিসাব করা হয়।","The estimate is limited to 500 learners."),14,color=Muted)
                }
            }
        } else item {
            Label(if(amount) tr("হিসাব দেখতে পূর্ণ টাকায় বাজেট লিখুন।","Enter a positive whole-taka budget for an estimate.")
                else tr("১ থেকে ৫০০-এর মধ্যে একটি পূর্ণ সংখ্যা লিখুন।","Enter a whole number from 1 to 500."),15,color=Muted)
        }
        item { Label(tr("এই হিসাবে টাকা পাঠানো বা আসন সংরক্ষণ হয় না। চূড়ান্ত অঙ্ক সীরাহ পড়ি নিশ্চিত করবে।",
            "This does not send money or reserve places. Seerahpori confirms the final amount."),14,color=Muted) }
    }
}
@Composable
private fun EstimateRow(label:String,value:String,tag:String) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
        Label(label,15,modifier=Modifier.weight(1f));Label(value,17,FontWeight.SemiBold,modifier=Modifier.testTag(tag))
    }
}
