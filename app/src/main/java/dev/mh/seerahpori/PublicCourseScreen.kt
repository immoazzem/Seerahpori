package dev.mh.seerahpori

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private data class CourseCategoryVisit(val source:String,val category:PublicCourseCategoryLink)
private data class CheckedCourseCatalog(val page:PublicCourseIndex?,val linkedDetail:PublicCourseDetail?=null)

private fun PublicCourseIndex.advertises(link:PublicCourseCategoryLink):Boolean =
    link.url!=Site.CATALOG && PublicCourseCategories.route(link.url)==link.url &&
        filters.singleOrNull { it.url==link.url }?.let { it.title==link.title && it.count>0 }==true

/** A restored visit is untrusted. Recheck the source link and the live filtered catalog,
 * including actual membership, before showing destination rows. Never infer a category
 * from the course badge or infer enrollment from public catalog membership. */
private fun CourseCategoryVisit.current(load:(String)->PublicCourseIndex,detail:(String)->PublicCourseDetail):PublicCourseIndex? {
    if(PublicCourseRoutes.detail(source)!=source || !source.startsWith(Site.CATALOG+"/") ||
        category.url==Site.CATALOG || PublicCourseCategories.route(category.url)!=category.url) return null
    val origin=detail(source)
    if(origin.url!=source || origin.bundle || origin.headerCategory!=category) return null
    return load(category.url).takeIf { page -> page.advertises(category) &&
        page.items.count { !it.bundle && it.url==source }==1 }
}

/** Public browsing never changes the authenticated course shelf or creates an enrollment. */
@Composable
internal fun PublicCourseCatalog(close:()->Unit,openPage:(String)->Unit,
    load:(String)->PublicCourseIndex = PublicCourseCategories::load,
    loadDetail:(String)->PublicCourseDetail = PublicCourseDetails::load,
    loadCampaign:()->CampaignInfo = PublicCampaign::fetch,
    loadBookList:(String)->PublicBookShelf = {PublicBooks.shelf(PublicBooks.fetch(it))},
    loadBookDetail:(String)->PublicBookDetail = {PublicBooks.detail(it,PublicBooks.fetch(it))},
    fromGift:GiftCourseLink?=null,loadGifts:()->DiscoveryInfo={ PublicDiscovery.load(Site.GIFT) },
    loadPolicy:(String)->PublicPolicy={ PublicServices.policy(it,PublicServices.fetch(it)) },fromGuide:String?=null) {
    // The linked catalog is a new browsing context, not a replacement for the course
    // and search that led to it. Each depth keeps its own saveable list/detail state.
    var visits by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val panes=rememberSaveableStateHolder()
    val depth=visits.size/3
    val entry=if(depth==0) null else {
        val index=(depth-1)*3
        CourseCategoryVisit(visits[index],PublicCourseCategoryLink(visits[index+1],visits[index+2]))
    }
    panes.SaveableStateProvider(depth) {
        CourseBrowserPane(entry,close={
            if(depth==0) close() else { panes.removeState(depth); visits=ArrayList(visits.dropLast(3)) }
        },openPage,load,loadDetail,loadCampaign,loadBookList,loadBookDetail,
            fromGift=if(depth==0) fromGift else null,fromGuide=if(depth==0) fromGuide else null,
            loadGifts=loadGifts,loadPolicy=loadPolicy,openCategory={ visit ->
            visits=ArrayList(visits).apply { add(visit.source);add(visit.category.url);add(visit.category.title) }
        })
    }
}

@Composable
private fun CourseBrowserPane(entry:CourseCategoryVisit?,close:()->Unit,openPage:(String)->Unit,
    load:(String)->PublicCourseIndex,loadDetail:(String)->PublicCourseDetail,loadCampaign:()->CampaignInfo,
    loadBookList:(String)->PublicBookShelf,loadBookDetail:(String)->PublicBookDetail,
    fromGift:GiftCourseLink?,fromGuide:String?,loadGifts:()->DiscoveryInfo,loadPolicy:(String)->PublicPolicy,openCategory:(CourseCategoryVisit)->Unit) {
    val initial=entry?.category?.url ?: Site.CATALOG
    var catalogUrl by rememberSaveable { mutableStateOf(initial) }
    var rootQuery by rememberSaveable { mutableStateOf("") }
    var categoryQuery by rememberSaveable { mutableStateOf("") }
    val query=if(catalogUrl==Site.CATALOG) rootQuery else categoryQuery
    val rootScroll=rememberLazyListState()
    val categoryScroll=key(catalogUrl) { rememberLazyListState() }
    val scope=rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    // Keep only identities for this list, not publisher text or an entitlement.
    var expandedCards by rememberSaveable(catalogUrl) { mutableStateOf(arrayListOf<String>()) }
    val linked=fromGift!=null || fromGuide!=null
    var selected by rememberSaveable(fromGift?.url,fromGuide) { mutableStateOf(fromGift?.url ?: fromGuide.orEmpty()) }
    var detailRefresh by remember { mutableIntStateOf(0) }
    val detailStates=rememberSaveableStateHolder()
    var relatedBundle by rememberSaveable { mutableStateOf("") }
    val displayedDetail=relatedBundle.ifEmpty { selected }
    var includedBook by rememberSaveable { mutableStateOf("") }
    var campaign by rememberSaveable { mutableStateOf(false) }
    var refundLabel by rememberSaveable { mutableStateOf("") }
    val up:()->Unit={
        when {
            refundLabel.isNotEmpty() -> refundLabel=""
            includedBook.isNotEmpty() -> includedBook=""
            campaign -> campaign=false
            relatedBundle.isNotEmpty() -> { detailStates.removeState(relatedBundle); relatedBundle="" }
            linked -> close()
            selected.isNotEmpty() -> { detailStates.removeState(selected); selected="" }
            catalogUrl!=initial -> { catalogUrl=initial; categoryQuery="" }
            else -> close()
        }
    }
    BackHandler(entry!=null || campaign || refundLabel.isNotEmpty() || selected.isNotEmpty() || catalogUrl!=Site.CATALOG,onBack=up)
    if(refundLabel.isNotEmpty()) {
        val source=selected;val label=refundLabel
        PublicServicesPage(Site.REFUND,up,openPage,loadPolicy=loadPolicy,courseRefundSource={
            if(fromGift!=null || relatedBundle.isNotEmpty() || includedBook.isNotEmpty() || campaign) null
            else CourseRefundSource.current(source,label,load,loadDetail)
        })
        return
    }
    if(displayedDetail==PublicCampaign.BUNDLE && includedBook.isNotEmpty() && PublicBookRoutes.detail(includedBook)==includedBook) {
        // The initiating bundle supplied this URL. The book catalog independently checks
        // live shelf membership before requesting any detail (including after restoration).
        key(includedBook) { PublicBookCatalog(up,openPage,loadBookList,loadBookDetail,includedBook) }
        return
    }
    if(campaign && displayedDetail==PublicCampaign.BUNDLE) {
        PublicCampaignPage(up,openPage,loadCampaign)
        return
    }
    Column(Modifier.fillMaxSize().testTag("public-course-catalog")) {
        Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
            IconAction(Glyph.BACK,tr("ফিরুন","Back"),onClick=up)
            Label(if(selected.isBlank()) tr("কোর্সের তালিকা","Course catalog") else tr("বিস্তারিত","Course details"),23,FontWeight.Bold,
                modifier=Modifier.weight(1f).padding(start=2.dp))
            IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh")) { if(selected.isBlank()) { expandedCards=arrayListOf(); refresh++ } else detailRefresh++ }
        }
        key(refresh,if(linked) detailRefresh else 0,linked && relatedBundle.isNotEmpty()) {
            Online(catalogUrl,{}, { target ->
                if(fromGuide!=null) {
                    // A bundled free guide identifies the requested course; it is not a live listing.
                    // Do not request a detail if that exact ordinary course is no longer on the index.
                    val index=if(selected==fromGuide && target==Site.CATALOG && courses.any { it.url==fromGuide })
                        load(Site.CATALOG) else null
                    val listed=index?.items?.singleOrNull { it.url==fromGuide }?.takeUnless { it.bundle }
                    val course=listed?.let { loadDetail(it.url) }?.takeIf { it.url==fromGuide && !it.bundle }
                    CheckedCourseCatalog(index?.takeIf { course!=null },course)
                } else if(fromGift==null) {
                    CheckedCourseCatalog(if(entry!=null && target==entry.category.url) entry.current(load,loadDetail) else load(target))
                } else {
                    // A retry, refresh or recreated process starts from the current gift link,
                    // not an old remembered course, checkout address or quoted gift price.
                    val verified=if(selected==fromGift.url && target==Site.CATALOG)
                        fromGift.read(loadGifts,{load(Site.CATALOG)},loadDetail) else null
                    CheckedCourseCatalog(verified?.catalog,verified?.course)
                }
            }) { checked ->
                val page=checked.page
                if(page==null) {
                    if(fromGuide!=null) {
                        Column(Modifier.testTag("guide-course-unavailable")) {
                            SummaryCard(tr("এই কোর্সের প্রকাশিত তথ্য নিশ্চিত করা যায়নি","Couldn’t verify this course’s details")) {
                                Action(tr("ফ্রি ক্লাসের তালিকায় ফিরুন","Back to free lessons"),onClick=up)
                            }
                        }
                        return@Online
                    }
                    if(fromGift!=null) {
                        Column(Modifier.testTag("gift-course-unavailable")) {
                            SummaryCard(tr("উপহারটির কোর্স এখন যাচাই করা যাচ্ছে না","Could not verify this gift’s course")) {
                                Action(tr("উপহারের তালিকায় ফিরুন","Back to gifts"),onClick=up)
                            }
                        }
                        return@Online
                    }
                    Column(Modifier.testTag("course-category-unavailable")) {
                        SummaryCard(tr("এই কোর্সের বিভাগ এখন যাচাই করা যাচ্ছে না","Could not verify this course’s category")) {
                            Action(tr("কোর্সে ফিরুন","Return to course"),onClick=up)
                        }
                    }
                    return@Online
                }
                val courses=page.items
                if(selected.isNotBlank()) {
                    if(courses.none { it.url==selected }) {
                        SummaryCard(tr("আইটেমটি আর তালিকায় নেই","This item is no longer listed")) {
                            Action(tr("তালিকায় ফিরুন","Return to catalog"),onClick=up)
                        }
                    } else key(selected,detailRefresh,relatedBundle.isNotEmpty()) {
                        val displayOrigin:@Composable (PublicCourseDetail)->Unit = { origin ->
                            if(origin.url==selected) {
                                val show:@Composable (PublicCourseDetail,PublicCourse?)->Unit={ details,listing ->
                                    detailStates.SaveableStateProvider(details.url) {
                                        PublicCourseDetailsPage(details,openPage,reloadIntro=loadDetail,listing=listing,allowAccessGuide=!linked && relatedBundle.isEmpty(),openBook={ url ->
                                            if(details.bundle && details.url==PublicCampaign.BUNDLE &&
                                                PublicBookRoutes.detail(url)==url && details.included.any { it.url==url }) {
                                                includedBook=url
                                            }
                                        },openRefund=details.refundPolicy?.takeIf { link ->
                                            fromGift==null && relatedBundle.isEmpty() && details.url==selected &&
                                                !details.bundle && link.url==Site.REFUND
                                        }?.let { link -> { refundLabel=link.label } },openRelated={ url ->
                                            if(!details.bundle && details.url==selected &&
                                                PublicCourseRoutes.relatedBundle(details.url,details.relatedBundle)==url) {
                                                relatedBundle=url
                                            }
                                        },openCategory=details.headerCategory?.takeIf {
                                            !details.bundle && details.url==selected && page.advertises(it)
                                        }?.let { link -> { openCategory(CourseCategoryVisit(details.url,link)) } },openCampaign={
                                            // Preserve the original campaign return-to-top behavior for this bundle only.
                                            detailStates.removeState(details.url)
                                            campaign=true
                                        })
                                    }
                                }
                                if(relatedBundle.isEmpty()) show(origin,courses.singleOrNull { it.url==selected })
                                else PublicRelatedBundle(origin,relatedBundle,load,loadDetail,openPage,show)
                            }
                        }
                        if(!linked) Online(selected,{},loadDetail,content=displayOrigin)
                        else checked.linkedDetail?.let { displayOrigin(it) }
                    }
                } else {
                val results=PublicCourses.search(courses,query)
                val scroll=if(catalogUrl==Site.CATALOG) rootScroll else categoryScroll
                LazyColumn(Modifier.fillMaxSize().testTag("public-course-list"),state=scroll,
                    contentPadding=PaddingValues(start=18.dp,end=18.dp,top=8.dp,bottom=24.dp),
                    verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    item {
                        Label(tr("সবার জন্য কোর্স","Public courses"),18,FontWeight.Bold,Pine)
                        Label(tr("এটি আপনার ভর্তি হওয়া কোর্সের তালিকা নয়। অফার ও প্রবেশাধিকার সাইটে যাচাই করুন।",
                            "This is the public catalog, not your enrolled courses. Confirm current offers and access on the official site."),13,color=Muted)
                        OutlinedTextField(query,{
                            if(catalogUrl==Site.CATALOG) rootQuery=it.take(100) else categoryQuery=it.take(100)
                            scope.launch { scroll.scrollToItem(0) }
                        },singleLine=true,
                            shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth().testTag("public-course-search"),
                            placeholder={ Label(tr("কোর্স খুঁজুন","Search courses"),14,color=Muted) })
                        if(page.filters.isNotEmpty()) LazyRow(Modifier.testTag("course-category-nav"),
                            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            items(page.filters,key={it.url}) { filter ->
                                val suffix=if(filter.url==Site.CATALOG) "all" else filter.url.substringAfter("category=")
                                FilterChip(selected=catalogUrl==filter.url,onClick={
                                    if(catalogUrl!=filter.url && PublicCourseCategories.route(filter.url)==filter.url) {
                                        categoryQuery=""; catalogUrl=filter.url
                                    }
                                },modifier=Modifier.testTag("course-filter-"+suffix),
                                    label={ Label(filter.title+" · "+tr(filter.count.bangla(),filter.count.toString()),13) })
                            }
                        }
                        Label(tr(results.size.bangla()+"টি ফলাফল",results.size.toString()+" results"),14,color=Muted)
                    }
                    if(results.isEmpty()) item {
                        SummaryCard(if(courses.isEmpty() && catalogUrl!=Site.CATALOG)
                            tr("এই বিভাগে সাইটে কোনো কোর্স নেই","The site lists no courses in this category")
                            else if(courses.isEmpty()) tr("সাইটে কোনো কোর্স নেই","The site lists no courses")
                            else tr("কোর্স পাওয়া যায়নি","No matching courses"))
                    }
                    items(results,key={ it.url }) { course ->
                        SummaryCard(course.title) {
                            if(course.bundle) Label(tr("বান্ডেল","Bundle"),13,FontWeight.Bold,Pine)
                            if(course.category.isNotBlank()) Label(course.category,13,color=Muted)
                            if(course.bundleCount.isNotBlank()) Label(course.bundleCount,13,color=Muted)
                            if(course.price.isNotBlank()) Label(course.price,21,FontWeight.Bold,Pine)
                            else Label(tr("মূল্য সাইটে দেখুন","Check price on site"),13,color=Muted)
                            if(course.original.isNotBlank()) Label(tr("আগের মূল্য · ","Previous price · ")+course.original,12,color=Muted)
                            if(course.offer.isNotBlank()) Label(course.offer,12,FontWeight.Medium,Pine)
                            PublicCardSummary(course,course.url in expandedCards) {
                                expandedCards=ArrayList(expandedCards).apply {
                                    if(!remove(course.url)) add(course.url)
                                }
                            }
                            Action(tr("বিস্তারিত দেখুন","View details"),
                                Modifier.fillMaxWidth(),onClick={
                                    if(PublicCourseRoutes.detail(course.url)==course.url) { selected=course.url; detailRefresh=0 }
                                })
                        }
                    }
                }
                }
            }
        }
    }
}

/** A filtered category need not contain the advertised bundle. Recheck the source course
 * and the full public catalog, without changing either of the learner's search contexts. */
@Composable
private fun PublicRelatedBundle(origin:PublicCourseDetail,target:String,loadCatalog:(String)->PublicCourseIndex,
    loadDetail:(String)->PublicCourseDetail,openPage:(String)->Unit,show:@Composable (PublicCourseDetail,PublicCourse?)->Unit) {
    val unavailable:@Composable (String)->Unit={ title ->
        SummaryCard(title) {
            TextButton(onClick={openPage(origin.url)},modifier=Modifier.testTag("related-bundle-official-course")) {
                Label(tr("অফিসিয়াল কোর্স পাতা ↗","Open official course page ↗"),14,color=Pine)
            }
        }
    }
    if(origin.bundle || PublicCourseRoutes.relatedBundle(origin.url,origin.relatedBundle)!=target) {
        unavailable(tr("এই কোর্সে বান্ডেলটির লিংক আর নেই","This course no longer links to that bundle"))
        return
    }
    Online(Site.CATALOG,{},loadCatalog) { index ->
        val listing=index.items.singleOrNull { it.bundle && it.url==target }
        if(listing==null) {
            unavailable(tr("বান্ডেলটি এখন তালিকায় নেই","This bundle is no longer listed"))
        } else Online(target,{},loadDetail) { details ->
            if(details.bundle && details.url==target) show(details,listing)
            else unavailable(tr("বান্ডেলের তথ্য যাচাই করা যায়নি","Could not verify this bundle"))
        }
    }
}

@Composable
internal fun PublicCourseDetailsPage(info:PublicCourseDetail,openPage:(String)->Unit,
    openBook:((String)->Unit)?=null,openRelated:((String)->Unit)?=null,openCampaign:(()->Unit)?=null,openCategory:(()->Unit)?=null,
    reloadIntro:(String)->PublicCourseDetail={PublicCourseDetails.parse(it,PublicCourseDetails.fetch(it))},
    offerMedia:Boolean=true,openRefund:(()->Unit)?=null,listing:PublicCourse?=null,allowAccessGuide:Boolean=false) {
    val intro=info.introduction?.takeIf { offerMedia && !info.bundle && it.course==info.url }
    val showAccessEntry=allowAccessGuide && info.advertisesAccessGuide && !info.bundle &&
        listing?.let { !it.bundle && it.url==info.url && it.title==info.title }==true
    val showSummaryEntry=allowAccessGuide && info.bundle && info.advertisesBundleSummary && info.url==PublicCampaign.BUNDLE &&
        listing?.let { it.bundle && it.url==info.url && it.title==info.title }==true
    var summaryOpen by remember(info) { mutableStateOf(false) }
    if(summaryOpen && showSummaryEntry) BundleOrderDialog(info,reloadIntro) { summaryOpen=false }
    var accessOpen by remember(info) { mutableStateOf(false) }
    if(accessOpen && showAccessEntry) EnrollmentAccessDialog(info,reloadIntro) { accessOpen=false }
    var showIntro by remember(info.url,intro) { mutableStateOf(false) }
    if(showIntro && intro!=null) CourseIntroductionPlayer(intro,reloadIntro,openPage) { showIntro=false }
    var overviewExpanded by rememberSaveable(info.url) { mutableStateOf(false) }
    val homeworkCount=remember(info.modules) { info.modules.sumOf { m -> m.lessons.count { it.advertisesHomework } } }
    var markedOnly by rememberSaveable(info.url,homeworkCount>0) { mutableStateOf(false) }
    val onlyMarked=markedOnly && homeworkCount>0
    val freeCount=remember(info.modules) { info.modules.sumOf { m -> m.lessons.count { it.free } } }
    var query by rememberSaveable(info.url) { mutableStateOf("") }
    var freeOnly by rememberSaveable(info.url,freeCount>0) { mutableStateOf(false) }
    val onlyFree=freeOnly && freeCount>0
    val searching=query.isNotBlank()
    val outline=remember(info.modules,query,onlyFree,onlyMarked) {
        findPublicOutline(info.modules,query,onlyFree,onlyMarked)
    }
    LazyColumn(Modifier.fillMaxSize().testTag("public-course-detail"),
        contentPadding=PaddingValues(18.dp,8.dp,18.dp,24.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        item {
            SummaryCard(info.title) {
                if(info.bundle) Label(tr("বান্ডেল","Bundle"),14,FontWeight.Bold,Pine)
                if(openCategory!=null && info.headerCategory!=null) {
                    TextButton(onClick=openCategory,modifier=Modifier.testTag("course-header-category")) {
                        Label(info.headerCategory.title,14,color=Pine)
                    }
                } else if(info.category.isNotBlank()) Label(info.category,14,color=Muted)
                if(intro!=null) Action(tr("কোর্সের পরিচিতি দেখুন","Watch course introduction"),
                    Modifier.fillMaxWidth().testTag("course-introduction")) { showIntro=true }
                info.primaryFreePreview?.takeIf { target ->
                    offerMedia && !info.bundle && Student.preview(target)?.url==info.url &&
                        info.modules.sumOf { mod -> mod.lessons.count { it.free && it.preview==target } }==1
                }?.let { preview ->
                    Action(tr("ফ্রি ক্লাস দেখুন","Watch a free class"),
                        Modifier.fillMaxWidth().testTag("course-primary-free-preview"),onClick={openPage(preview)})
                }
                info.overview.firstOrNull()?.let { Label(it,14) }
                if(info.overview.size>1) TextButton(onClick={overviewExpanded=!overviewExpanded}) {
                    Label(if(overviewExpanded) tr("সংক্ষেপে দেখুন","Show less")
                        else tr("পুরো পরিচিতি পড়ুন","Read full overview"),14,color=Pine)
                }
                if(info.stats.isNotEmpty()) Label(info.stats.joinToString(" · "),14,color=Muted)
            }
        }
        if(overviewExpanded) items(info.overview.drop(1)) { paragraph ->
            SelectionContainer { Label(paragraph,15,modifier=Modifier.padding(horizontal=4.dp)) }
        }
        items(info.instructors) { teacher ->
            var showBio by rememberSaveable(info.url,teacher.name,teacher.biography) { mutableStateOf(false) }
            SummaryCard(tr("শিক্ষক · ","Instructor · ")+teacher.name) {
                if(teacher.designation.isNotBlank()) Label(teacher.designation,14,color=Muted)
                if(teacher.biography.isNotEmpty()) {
                    TextButton(onClick={showBio=!showBio}) {
                        Label(if(showBio) tr("পরিচিতি গুটিয়ে নিন","Hide biography")
                            else tr(teacher.name+" সম্পর্কে","About "+teacher.name),14,color=Pine)
                    }
                    if(showBio) teacher.biography.forEach { paragraph -> SelectionContainer { Label(paragraph,14) } }
                }
            }
        }
        item {
            SummaryCard(tr("সাইটে প্রদর্শিত মূল্য","Published price")) {
                OrdinaryCourseFeeDisplay(info)
                Label(tr("মূল্য, অফার, ভর্তি ও প্রবেশাধিকার অফিসিয়াল সাইটে যাচাই করুন।",
                    "Confirm price, offers, enrollment and access on the official site."),13,color=Muted)
                val canonical=PublicCourseRoutes.detail(info.url)==info.url
                val bundlePage=info.bundle && info.url.startsWith(Site.ROOT+"/bundles/")
                val coursePage=!info.bundle && info.url.startsWith(Site.CATALOG+"/")
                if(canonical && coursePage) info.paymentNotice?.let { copy ->
                    Label(tr("পেমেন্ট নিয়ে প্রকাশকের তথ্য","Payment information from the publisher"),13,FontWeight.Medium,Muted)
                    Label(copy,14,modifier=Modifier.testTag("course-payment-notice"))
                }
                if(canonical && coursePage && openRefund!=null && info.refundPolicy?.url==Site.REFUND) {
                    TextButton(onClick=openRefund,modifier=Modifier.testTag("course-refund-policy")) {
                        Label(tr("রিফান্ড নীতি পড়ুন","Read refund policy"),14,color=Pine)
                    }
                }
                if(canonical && coursePage && showAccessEntry) {
                    TextButton(onClick={accessOpen=true},modifier=Modifier.testTag("course-access-guide")) {
                        Label(tr("ভর্তির পরে কোন অ্যাকাউন্টে কোর্স পাব?", "Which account will get the course?"),14,color=Pine)
                    }
                }
                if(showSummaryEntry) {
                    TextButton(onClick={summaryOpen=true},modifier=Modifier.testTag("bundle-order-summary")) {
                        Label(tr("অর্ডার সারাংশে মূল্য দেখুন","Check the bundle order summary"),14,color=Pine)
                    }
                }
                val coupon=canonical && info.hasPublishedCouponEntry && (bundlePage || coursePage)
                if(coupon) {
                    val notice=if(bundlePage) tr("অফিসিয়াল বান্ডেল পাতায় কুপন কোড দেওয়ার অপশন আছে। এই অ্যাপে কোড যাচাই হয় না।",
                        "The official bundle page offers coupon entry. This app does not check codes or eligibility.")
                    else tr("অফিসিয়াল কোর্স পাতায় কুপন কোড দেওয়ার জায়গা আছে। এই অ্যাপে কোড যাচাই করা হয় না।",
                        "You can enter a coupon code on the official course page. This app does not check codes or eligibility.")
                    Label(notice,14,modifier=Modifier.testTag(if(bundlePage) "bundle-coupon-notice" else "course-coupon-notice"))
                }
                val destination=when {
                    coupon && bundlePage -> tr("অফিসিয়াল বান্ডেল পাতা দেখুন ↗","Open official bundle page ↗")
                    coupon && coursePage -> tr("অফিসিয়াল কোর্স পাতা দেখুন ↗","Open official course page ↗")
                    else -> tr("অফিসিয়াল পাতা দেখুন ↗","Open official page ↗")
                }
                val handoff=if(coupon) Modifier.testTag(if(bundlePage) "coupon-official-bundle" else "coupon-official-course") else Modifier
                Action(destination,Modifier.fillMaxWidth().then(handoff),
                    onClick={if(PublicCourseRoutes.detail(info.url)==info.url) openPage(info.url)})
            }
        }
        info.bundleComparison?.takeIf { evidence -> info.bundle && info.url==evidence.url && info.title==evidence.title &&
            evidence.agrees(listing) }?.let { comparison ->
            item {
                SummaryCard(tr("হিসাবটা দেখুন","Bundle price comparison"),modifier=Modifier.testTag("bundle-price-comparison")) {
                    Label(tr("আলাদা আলাদা কিনলে","Bought separately")+" · "+comparison.separately,15)
                    Label(tr("বান্ডেলে নিলে","Bundle price")+" · "+comparison.bundlePrice,15,FontWeight.Bold)
                    Label(tr("আপনার সাশ্রয়","You save")+" · "+comparison.saving+" ("+comparison.percent+
                        tr("% কম","% less")+")",15,color=Pine)
                }
            }
        }
        items(info.points) { section ->
            SummaryCard(section.title) { section.items.forEach { Label("• "+it,14) } }
        }
        if(info.modules.isNotEmpty()) {
            item { Column {
                Label(tr("কোর্সের পাঠ্যক্রম","Public course outline"),18,FontWeight.Bold)
                OutlinedTextField(value=query,onValueChange={query=it.take(160)},singleLine=true,
                    label={Label(tr("ক্লাসের নাম বা নম্বর","Class title or number"),14)},
                    modifier=Modifier.fillMaxWidth().testTag("catalog-outline-query"))
                if(freeCount>0) FilterChip(selected=onlyFree,onClick={freeOnly=!onlyFree},
                    modifier=Modifier.testTag("catalog-outline-free"),
                    label={Label(tr("শুধু ফ্রি ক্লাস ("+freeCount.bangla()+")","Free classes only ("+freeCount+")"),14)})
                HomeworkFilterChip(homeworkCount,onlyMarked) { markedOnly=!onlyMarked }
            } }
            if(outline.isEmpty()) item { Label(tr("কোনো ক্লাস মেলেনি","No matching classes"),14,
                modifier=Modifier.testTag("catalog-outline-empty")) }
            items(outline,key={"public-module:"+it.first}) { (index,module) ->
                var expanded by rememberSaveable(info.url,index) { mutableStateOf(false) }
                SummaryCard(module.title) {
                    if(!searching && !onlyFree && !onlyMarked && module.meta.isNotBlank()) Label(module.meta,13,color=Muted)
                    if(!searching) TextButton(onClick={ expanded=!expanded },modifier=Modifier.testTag("course-module-toggle:"+index)) {
                        Label(if(expanded) tr("ক্লাস গুটিয়ে নিন","Collapse lessons") else tr("ক্লাস দেখুন","Show lessons"),14,color=Pine)
                    }
                    if(expanded || searching) module.lessons.forEach { lesson ->
                        Column(Modifier.fillMaxWidth().padding(vertical=5.dp)) {
                            Label(listOf(lesson.number,lesson.title).filter { it.isNotBlank() }.joinToString(" · "),14,
                                modifier=Modifier.testTag("course-lesson:"+lesson.number))
                            PublicHomeworkLabel(lesson)
                            if(offerMedia && lesson.preview!=null) TextButton(onClick={ lesson.preview.let(openPage) }) {
                                Label(tr("ফ্রি ক্লাস দেখুন","Watch free lesson"),14,color=Pine)
                            } else if(!offerMedia && lesson.free) Label(tr("ফ্রি ক্লাস","Free class"),12,color=Muted)
                            else if(lesson.free) Label(tr("ফ্রি ক্লাস অফিসিয়াল পাতায় দেখুন","Free lesson on official page"),12,color=Muted)
                            else Label(tr("প্রকাশিত পাঠ্যক্রম","Outline only"),12,color=Muted)
                        }
                    }
                }
            }
        }
        if(info.bundleIntros.isNotEmpty()) {
            item { Label(tr("প্রকাশকের বর্ণনা","From the publisher"),18,FontWeight.Bold) }
            items(info.bundleIntros) { intro ->
                SummaryCard(intro.title) {
                    intro.paragraphs.forEach { paragraph -> SelectionContainer { Label(paragraph,15) } }
                }
            }
        }
        if(info.included.isNotEmpty()) {
            if(info.bundleIntros.none { it.introducesItems })
                item { Label(tr("বান্ডেলে যা আছে","Included in bundle"),18,FontWeight.Bold) }
            items(info.included) { entry ->
                SummaryCard(entry.title) {
                    if(entry.meta.isNotBlank()) Label(entry.meta,13,color=Muted)
                    if(entry.price.isNotBlank()) Label(entry.price,14,color=Pine)
                    if(openCampaign!=null && entry.url==PublicCampaign.URL && info.url==PublicCampaign.BUNDLE) {
                        TextButton(onClick=openCampaign,modifier=Modifier.testTag("view-campaign")) {
                            Label(tr("ক্যাম্পেইনের শর্ত দেখুন","View campaign terms"),14,color=Pine)
                        }
                    } else if(openBook!=null && info.bundle && info.url==PublicCampaign.BUNDLE && entry.url!=null &&
                        PublicBookRoutes.detail(entry.url)==entry.url) {
                        TextButton(onClick={openBook(entry.url)},modifier=Modifier.testTag("included-item:"+entry.url)) {
                            Label(tr("বইয়ের তথ্য দেখুন","View book details"),14,color=Pine)
                        }
                    } else if(entry.url!=null) TextButton(modifier=Modifier.testTag("included-item:"+entry.url),onClick={
                        if(PublicCourseRoutes.detail(entry.url)==entry.url || PublicBookRoutes.detail(entry.url)==entry.url)
                            openPage(entry.url)
                    }) { Label(tr("অফিসিয়াল পাতা ↗","Official item page ↗"),14,color=Pine) }
                }
            }
        }
        if(info.bonus.isNotEmpty()) item {
            SummaryCard(tr("সাইটে প্রকাশিত অতিরিক্ত সুবিধা","Published extras")) {
                info.bonus.forEach { Label("• "+it,14) }
            }
        }
        val related=PublicCourseRoutes.relatedBundle(info.url,info.relatedBundle)
        if(openRelated!=null && !info.bundle && related!=null) item {
            SummaryCard(tr("সম্পর্কিত বান্ডেল","Related bundle")) {
                Action(tr("বান্ডেলের বিস্তারিত দেখুন","View bundle details"),Modifier.fillMaxWidth(),onClick={openRelated(related)})
            }
        }
        if(info.faq.isNotEmpty()) {
            item { Label(tr("সাধারণ প্রশ্ন","Course FAQ"),18,FontWeight.Bold) }
            items(info.faq) { entry -> PublicFaqCard(entry) }
        }
    }
}

@Composable
private fun PublicFaqCard(entry:PublicFaq) {
    var expanded by rememberSaveable(entry.question) { mutableStateOf(false) }
    SummaryCard(entry.question) {
        TextButton(onClick={expanded=!expanded}) {
            Label(if(expanded) tr("উত্তর গুটান","Hide answer") else tr("উত্তর দেখুন","Show answer"),14,color=Pine)
        }
        if(expanded) Label(entry.answer,14)
    }
}

@Composable
internal fun PublicHelpPage(close:()->Unit,openPage:(String)->Unit,
    openSupport:((PublicSupportAction)->Boolean)?=null,
    load:(String)->PublicHelpInfo = { PublicHelp.parse(PublicHelp.fetch()) }) {
    val context=LocalContext.current
    var missingHandler by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().testTag("public-help")) {
        Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
            IconAction(Glyph.BACK,tr("ফিরুন","Back"),onClick=close)
            Label(tr("সহায়তা ও যোগাযোগ","Help and contact"),22,FontWeight.Bold,modifier=Modifier.weight(1f))
            IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh")) { refresh++ }
        }
        key(refresh) {
            Online(PublicHelp.ROOT,{},load) { info ->
                LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(18.dp,8.dp,18.dp,24.dp),
                    verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    item {
                        SummaryCard(tr("অফিসিয়াল যোগাযোগ","Official contact")) {
                            SelectionContainer {
                                Column {
                                    if(info.phone.isNotBlank()) Label(tr("ফোন · ","Phone · ")+info.phone,16,FontWeight.SemiBold)
                                    if(info.address.isNotBlank()) Label(info.address,14)
                                }
                            }
                            if(info.support.isNotEmpty()) {
                                Label(tr("অ্যাপ বেছে নিয়ে যোগাযোগ করুন। এই অ্যাপ নিজে কল বা বার্তা পাঠায় না।",
                                    "Choose an external app. No call or message is sent by this app."),13,color=Muted)
                                info.support.forEach { support ->
                                    val label=when(support.channel) {
                                        SupportChannel.Dial -> tr("সাপোর্টে কল করুন","Call support")
                                        SupportChannel.WhatsApp -> tr("হোয়াটসঅ্যাপে সাপোর্ট","WhatsApp support")
                                    }
                                    Action(label,Modifier.fillMaxWidth(),onClick={
                                        val ok=PublicSupportRoutes.valid(support) && (openSupport?.invoke(support)
                                            ?: PublicSupportIntents.open(context,support,label))
                                        missingHandler=!ok
                                    })
                                }
                            }
                            if(missingHandler) Label(tr("উপযুক্ত অ্যাপ পাওয়া যায়নি। অফিসিয়াল সাইট ব্যবহার করুন।",
                                "No compatible app found. You can use the official site."),13,color=Muted)
                            Action(tr("সাইটে যোগাযোগ দেখুন ↗","Open official site ↗"),Modifier.fillMaxWidth(),onClick={openPage(PublicHelp.ROOT)})
                        }
                    }
                    if(info.faq.isNotEmpty()) item { Label(tr("সাধারণ প্রশ্ন","Frequently asked questions"),18,FontWeight.Bold) }
                    items(info.faq) { entry -> PublicFaqCard(entry) }
                }
            }
        }
    }
}
