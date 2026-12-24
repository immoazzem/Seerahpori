package dev.mh.seerahpori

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

/** Public browsing never changes the authenticated course shelf or creates an enrollment. */
@Composable
internal fun PublicCourseCatalog(close:()->Unit,openPage:(String)->Unit,
    load:(String)->List<PublicCourse> = { PublicCourses.list(PublicCourses.fetch(it)) }) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().testTag("public-course-catalog")) {
        Row(Modifier.fillMaxWidth().padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
            IconAction(Glyph.BACK,tr("ফিরুন","Back"),onClick=close)
            Label(tr("কোর্সের তালিকা","Course catalog"),23,FontWeight.Bold,
                modifier=Modifier.weight(1f).padding(start=2.dp))
            IconAction(Glyph.REFRESH,tr("হালনাগাদ","Refresh")) { refresh++ }
        }
        key(refresh) {
            Online(Site.CATALOG,{},load) { courses ->
                val categories=courses.map { it.category }.filter { it.isNotBlank() }.distinct()
                val activeCategory=category.takeIf { it in categories }.orEmpty()
                val results=PublicCourses.search(courses,query,activeCategory)
                val scroll=rememberLazyListState()
                LaunchedEffect(query,activeCategory) { scroll.scrollToItem(0) }
                LazyColumn(Modifier.fillMaxSize().testTag("public-course-list"),state=scroll,
                    contentPadding=PaddingValues(start=18.dp,end=18.dp,top=8.dp,bottom=24.dp),
                    verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    item {
                        Label(tr("সবার জন্য কোর্স","Public courses"),18,FontWeight.Bold,Pine)
                        Label(tr("এটি আপনার ভর্তি হওয়া কোর্সের তালিকা নয়। অফার ও প্রবেশাধিকার সাইটে যাচাই করুন।",
                            "This is the public catalog, not your enrolled courses. Confirm current offers and access on the official site."),13,color=Muted)
                        OutlinedTextField(query,{ query=it.take(100) },singleLine=true,
                            shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth().testTag("public-course-search"),
                            placeholder={ Label(tr("কোর্স খুঁজুন","Search courses"),14,color=Muted) })
                        if(categories.isNotEmpty()) LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            item { FilterChip(activeCategory.isBlank(),{ category="" },
                                label={ Label(tr("সব","All"),13) }) }
                            items(categories) { value ->
                                FilterChip(activeCategory==value,{ category=value },label={ Label(value,13) })
                            }
                        }
                        Label(tr(results.size.bangla()+"টি ফলাফল",results.size.toString()+" results"),14,color=Muted)
                    }
                    if(results.isEmpty()) item { SummaryCard(tr("কোর্স পাওয়া যায়নি","No matching courses")) }
                    items(results,key={ it.url }) { course ->
                        SummaryCard(course.title) {
                            if(course.bundle) Label(tr("বান্ডেল","Bundle"),13,FontWeight.Bold,Pine)
                            if(course.category.isNotBlank()) Label(course.category,13,color=Muted)
                            if(course.bundleCount.isNotBlank()) Label(course.bundleCount,13,color=Muted)
                            if(course.price.isNotBlank()) Label(course.price,21,FontWeight.Bold,Pine)
                            else Label(tr("মূল্য সাইটে দেখুন","Check price on site"),13,color=Muted)
                            if(course.original.isNotBlank()) Label(tr("আগের মূল্য · ","Previous price · ")+course.original,12,color=Muted)
                            if(course.offer.isNotBlank()) Label(course.offer,12,FontWeight.Medium,Pine)
                            Action(tr("অফিসিয়াল পাতা দেখুন ↗","Open official page ↗"),
                                Modifier.fillMaxWidth(),onClick={
                                    if(PublicCourseRoutes.detail(course.url)==course.url) openPage(course.url)
                                })
                        }
                    }
                }
            }
        }
    }
}
