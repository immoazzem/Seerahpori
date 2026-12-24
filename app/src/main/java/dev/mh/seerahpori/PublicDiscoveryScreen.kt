package dev.mh.seerahpori

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun PublicDiscoveryPage(route:String,close:()->Unit,openRoute:(String)->Unit,openOfficial:(String)->Unit,
    load:(String)->DiscoveryInfo={ PublicDiscovery.parse(it,PublicDiscovery.fetch(it)) }) {
    var refresh by remember(route) { mutableIntStateOf(0) }
    if(!PublicDiscovery.allowed(route)) return
    val scholarship=route==Site.SCHOLARSHIP || route==Site.SCHOLARSHIP_APPLY
    Column(Modifier.fillMaxSize().testTag("public-discovery")) {
        Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
            IconAction(Glyph.BACK,tr("ফিরুন","Back"),onClick=close)
            Label(when(route) {
                Site.WORKSHOPS -> tr("কর্মশালা","Workshops")
                Site.GIFT -> tr("উপহার","Gifts")
                else -> tr("বৃত্তি","Scholarships")
            },23,FontWeight.Bold,modifier=Modifier.weight(1f))
            IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh")) { refresh++ }
        }
        if(scholarship) Row(Modifier.fillMaxWidth().padding(horizontal=18.dp),
            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            FilterChip(route==Site.SCHOLARSHIP,{ openRoute(Site.SCHOLARSHIP) },
                label={ Label(tr("দিন","Give")) })
            FilterChip(route==Site.SCHOLARSHIP_APPLY,{ openRoute(Site.SCHOLARSHIP_APPLY) },
                label={ Label(tr("গ্রহণ করুন","Receive")) })
        }
        Action(tr("অফিসিয়াল পৃষ্ঠা খুলুন ↗","Open official page ↗"),
            Modifier.fillMaxWidth().padding(horizontal=18.dp).testTag("discovery-official"),
            onClick={ openOfficial(route) })
        key(route,refresh) {
            Online(route,{},load) { result ->
                if(result.route==route) LazyColumn(Modifier.fillMaxSize().testTag("public-discovery-list"),
                    contentPadding=PaddingValues(18.dp,12.dp,18.dp,24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    item {
                        SummaryCard(result.title) {
                            Label(result.lead,15)
                            Label(tr("এটি পাবলিক তথ্য। ভর্তি, আবেদন, উপহার বা অর্থ প্রদান এখানে হয় না।",
                                "Public information only. Enrollment, applications, gifts and payments are not performed here."),13,color=Muted)
                        }
                    }
                    if(result.notices.isNotEmpty()) item {
                        SummaryCard(tr("তথ্য","Information")) { result.notices.forEach { Label(it,15) } }
                    }
                    items(result.cards) { card ->
                        SummaryCard(card.title) {
                            if(card.summary.isNotBlank()) Label(card.summary,15)
                            if(card.price.isNotBlank()) Label(tr("প্রকাশিত মূল্য · ","Published price · ")+card.price,17,FontWeight.Bold,Pine)
                            if(card.previousPrice.isNotBlank()) Label(tr("আগের মূল্য · ","Previous price · ")+card.previousPrice,13,color=Muted)
                        }
                    }
                }
            }
        }
    }
}
