package dev.mh.seerahpori

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun PublicDiscoveryPage(route:String,close:()->Unit,openRoute:(String)->Unit,openOfficial:(String)->Unit,
    loadCourseIndex:(String)->PublicCourseIndex=PublicCourseCategories::load,
    loadCourseDetail:(String)->PublicCourseDetail=PublicCourseDetails::load,
    readCampaignDocument:(String)->org.jsoup.nodes.Document=CampaignCounts::fetch,
    load:(String)->DiscoveryInfo=PublicDiscovery::load) {
    var refresh by remember(route) { mutableIntStateOf(0) }
    if(!PublicDiscovery.allowed(route)) return
    val scholarship=route==Site.SCHOLARSHIP || route==Site.SCHOLARSHIP_APPLY
    // Local disclosure only: preserve this visit across native detail/Back, but not a Refresh or relaunch.
    var expandedTopics by remember(route,refresh) { mutableStateOf<GiftCourseLink?>(null) }
    val shelfScroll=key(route) { rememberLazyListState() }
    // Save public identity, not a publisher page or a quote. Re-open/recreation must revalidate.
    var chosenUrl by rememberSaveable(route) { mutableStateOf("") }
    var chosenTitle by rememberSaveable(route) { mutableStateOf("") }
    var chosenUnit by rememberSaveable(route) { mutableLongStateOf(0L) }
    var gift by rememberSaveable(route) { mutableStateOf(arrayListOf<String>()) }
    var giftCourse by rememberSaveable(route) { mutableStateOf(arrayListOf<String>()) }
    if(route==Site.GIFT && giftCourse.size==2) {
        val up:()->Unit={ giftCourse=arrayListOf() }
        val entry=GiftCourseLink(giftCourse[0],giftCourse[1])
        BackHandler(onBack=up)
        // Only the gift identity above may survive Activity/process recreation. Preserve
        // in-session Back stacks, but never restore a nested catalog, book or campaign
        // before the source gift and ordinary course have been checked again.
        CompositionLocalProvider(LocalSaveableStateRegistry provides null) {
            PublicCourseCatalog(up,openOfficial,loadCourseIndex,loadCourseDetail,
                fromGift=entry,loadGifts={load(Site.GIFT)})
        }
        return
    }
    var campaign by rememberSaveable(route) { mutableStateOf(arrayListOf<String>()) }
    if(route==Site.SCHOLARSHIP && campaign.size==4) {
        val up:()->Unit={ campaign=arrayListOf() }
        val selected=CampaignChoice(campaign[0],campaign[1],campaign[2].toLong(),campaign[3].toLong())
        BackHandler(onBack=up)
        CampaignCountPage(selected,up) { CampaignCounts.load(selected,{load(Site.SCHOLARSHIP)},readCampaignDocument) }
        return
    }
    var guide by rememberSaveable(route) { mutableStateOf(arrayListOf<String>()) }
    if(route==Site.SCHOLARSHIP_APPLY && guide.size==3) {
        val back:()->Unit={ guide=arrayListOf() }
        BackHandler(onBack=back)
        ScholarshipApplicationGuidePage(ScholarshipGuideChoice(guide[0],guide[1],guide[2]),back) {
            ScholarshipApplications.load(it,{ load(Site.SCHOLARSHIP_APPLY) })
        }
        return
    }
    if(route==Site.GIFT && gift.size==4) {
        val up:()->Unit={ gift=arrayListOf() }
        BackHandler(onBack=up)
        PublicGiftPreviewPage(PublicGiftChoice(gift[0],gift[1],gift[2],gift[3]),up)
        return
    }
    if(route==Site.SCHOLARSHIP && chosenUrl.isNotEmpty()) {
        val returnToList:()->Unit={ chosenUrl="";chosenTitle="";chosenUnit=0L }
        BackHandler(onBack=returnToList)
        ScholarshipEstimatePage(ScholarshipOffer(chosenUrl,chosenTitle,chosenUnit),returnToList)
        return
    }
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
                    state=shelfScroll,contentPadding=PaddingValues(18.dp,12.dp,18.dp,24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    item {
                        SummaryCard(result.title) {
                            Label(result.lead,15)
                            Label(tr("এটি পাবলিক তথ্য। ভর্তি, আবেদন, উপহার বা অর্থ প্রদান এখানে হয় না।",
                                "Public information only. Enrollment, applications, gifts and payments are not performed here."),13,color=Muted)
                        }
                    }
                    if(scholarship && result.scholarshipSteps.isNotEmpty()) item {
                        val give=route==Site.SCHOLARSHIP
                        val kind=if(give) "give" else "receive"
                        SummaryCard(if(give) tr("স্কলারশিপ দেওয়ার ধাপ","How giving a scholarship works")
                            else tr("স্কলারশিপ আবেদনের ধাপ","How applying for a scholarship works")) {
                            result.scholarshipSteps.forEachIndexed { i,line ->
                                Label(line,15,modifier=Modifier.testTag("sch-process-"+kind+"-"+i))
                            }
                        }
                    }
                    if(route==Site.WORKSHOPS && result.workshopListingUnverified) item {
                        SummaryCard(tr("বর্তমান কর্মশালার তালিকা যাচাই করা যায়নি","Current workshop listings couldn’t be verified")) {
                            Label(tr("সর্বশেষ তারিখ ও সময় জানতে অফিসিয়াল পৃষ্ঠা দেখুন।",
                                "Check the official page for the latest dates and times."),15)
                        }
                    }
                    if(result.notices.isNotEmpty()) item {
                        SummaryCard(tr("তথ্য","Information")) { result.notices.forEach { Label(it,15) } }
                    }
                    items(result.cards) { card ->
                        SummaryCard(card.title) {
                            if(card.summary.isNotBlank()) Label(card.summary,15)
                            card.highlights?.takeIf { route==Site.GIFT && it.course==card.giftCourse &&
                                it.course.title==card.title && it.points.isNotEmpty() }?.let { topics ->
                                val slug=topics.course.url.substringAfterLast('/')
                                val expanded=expandedTopics==topics.course
                                TextButton(onClick={ expandedTopics=if(expanded) null else topics.course },
                                    modifier=Modifier.testTag("gift-topics-toggle-"+slug)) {
                                    Label(if(expanded) tr("শেখার বিষয়গুলো গুটিয়ে নিন","Hide course highlights")
                                        else tr("এই কোর্সে যা শিখবেন","What you’ll learn"),14,color=Pine)
                                }
                                if(expanded) topics.points.forEachIndexed { index,line ->
                                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                        Label("•",14,color=Muted)
                                        Label(line,14,modifier=Modifier.testTag("gift-topic-"+slug+"-"+index))
                                    }
                                }
                            }
                            if(card.price.isNotBlank()) Label(tr("প্রকাশিত মূল্য · ","Published price · ")+card.price,17,FontWeight.Bold,Pine)
                            if(card.previousPrice.isNotBlank()) Label(tr("আগের মূল্য · ","Previous price · ")+card.previousPrice,13,color=Muted)
                            card.giftCourse?.takeIf { route==Site.GIFT }?.let { course ->
                                Action(tr("কোর্সের বিস্তারিত দেখুন","View course details"),
                                    Modifier.fillMaxWidth().testTag("gift-course-open-"+course.url.substringAfterLast('/'))) {
                                    giftCourse=arrayListOf(course.url,course.title)
                                }
                            }
                            card.gift?.takeIf { route==Site.GIFT }?.let { chosen ->
                                Action(tr("উপহারের কার্ড সাজান","Preview gift card"),
                                    Modifier.fillMaxWidth().testTag("gift-preview-open-"+chosen.slug)) {
                                    gift=arrayListOf(chosen.slug,chosen.title,chosen.price,chosen.previous)
                                }
                            }
                            card.application?.takeIf { route==Site.SCHOLARSHIP_APPLY }?.let { chosen ->
                                Action(tr("আবেদনের আগে যা জানবেন","Before you apply"),
                                    Modifier.fillMaxWidth().testTag("sch-apply-open-"+chosen.url.substringAfterLast('/'))) {
                                    guide=arrayListOf(chosen.url,chosen.title,chosen.seats)
                                }
                            }
                            card.campaign?.takeIf { route==Site.SCHOLARSHIP }?.let { c ->
                                Action(tr("শিক্ষার্থীর সংখ্যা অনুযায়ী হিসাব দেখুন","Preview shares by learner count"),
                                    Modifier.fillMaxWidth().testTag("campaign-open-"+c.url.substringAfterLast('/'))) {
                                    campaign=arrayListOf(c.url,c.title,c.donor.toString(),c.publisher.toString())
                                }
                            }
                            card.planner?.takeIf { route==Site.SCHOLARSHIP }?.let { offer ->
                                Action(tr("স্কলারশিপের হিসাব দেখুন","Estimate a scholarship"),
                                    Modifier.fillMaxWidth().testTag("sch-estimate-open-"+offer.url.substringAfterLast('/'))) {
                                    chosenTitle=offer.title;chosenUnit=offer.unit;chosenUrl=offer.url
                                }
                            }
                        }
                    }
                    if(route==Site.GIFT && result.giftDeliveryNotes.isNotEmpty()) item {
                        SummaryCard(tr("প্রকাশকের তথ্য: উপহার যেভাবে পৌঁছায়","Publisher’s gift delivery information")) {
                            result.giftDeliveryNotes.forEach { (title,body) ->
                                Label(title,15,FontWeight.Bold)
                                Label(body,14)
                            }
                        }
                    }
                }
            }
        }
    }
}
