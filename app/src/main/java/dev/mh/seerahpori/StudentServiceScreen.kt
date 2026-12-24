package dev.mh.seerahpori

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Read-only display of the current, observed account service contract. */
@Composable
internal fun StudentServiceContent(view:StudentServiceView,navigate:(String)->Unit,official:(String)->Unit) {
    // This preview has no form state. It is deliberately discarded on Back, refresh and account change.
    var chosen by remember(view) { mutableStateOf<GiftChoice?>(null) }
    LazyColumn(Modifier.fillMaxSize().testTag("student-service-content"),contentPadding=PaddingValues(18.dp,10.dp,18.dp,24.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)) {
        when(view) {
            is SignedInGiftCatalog -> {
                item {
                    SummaryCard(view.title) {
                        Label(view.introduction,15)
                        Label(tr("এখানে কোর্স বেছে দাম দেখতে পারবেন। কাউকে উপহার পাঠানো বা টাকা পরিশোধ করা হবে না।",
                            "Choose a course to preview its price. No gift is sent and no payment is taken."),14,color=Muted)
                    }
                }
                item {
                    Column(Modifier.fillMaxWidth().selectableGroup(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Label(view.choiceLabel,16,FontWeight.SemiBold,Pine)
                        view.choices.forEachIndexed { index,offer ->
                            Row(Modifier.fillMaxWidth().testTag("gift-choice-$index").selectable(
                                selected=chosen==offer,role=Role.RadioButton,onClick={chosen=offer}
                            ).padding(vertical=8.dp)) {
                                RadioButton(selected=chosen==offer,onClick=null)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Label(offer.kind,13,color=Muted)
                                    Label(offer.title,16,FontWeight.SemiBold)
                                    Label(tr("বর্তমান দাম: ","Current price: ")+offer.price,15,color=Pine)
                                    offer.crossedPrice?.let { Label(tr("আগের দাম: ","Previous price: ")+it,13,color=Muted) }
                                }
                            }
                        }
                    }
                }
                chosen?.let { offer -> item {
                    SummaryCard(tr("আপনার বাছাই","Your selection"),offer.title,Modifier.testTag("gift-local-preview")) {
                        Label(tr("প্রদর্শিত দাম: ","Displayed price: ")+offer.price,16,FontWeight.SemiBold,Pine)
                    }
                } }
            }
            is AffiliateIntroduction -> {
                item {
                    SummaryCard(view.title) {
                        Label(view.lead,15)
                        Label(view.note,14,color=Muted)
                        Label(if(view.applicationAdvertised)
                            tr("সাইটে আবেদনের অপশন দেখানো হয়েছে। এখানে আবেদন করা হয় না।",
                                "The site advertises an application option. This app does not start an application.")
                            else tr("আবেদনের বর্তমান অবস্থা এখানে যাচাই করা হয়নি।",
                                "Application availability is not verified here."),13,color=Muted)
                    }
                }
                item { Label(tr("কীভাবে কাজ করে","How it works"),18,FontWeight.Bold,Pine) }
                items(view.steps) { step -> SummaryCard(step.number+" · "+step.text) }
                item {
                    Label(tr("শেয়ার করার জন্য প্রকাশিত পণ্য","Products shown by the program"),18,FontWeight.Bold,Pine)
                    Label(view.productHint,13,color=Muted)
                    Label(tr("প্রকাশিত কমিশন দেখানো হয়েছে। এটি পণ্যের দাম, আপনার ব্যালেন্স বা নিশ্চিত আয় নয়।",
                        "Displayed commission is the site's program information, not a product price, your balance or a guarantee of earnings."),13,color=Muted)
                }
                items(view.products) { product ->
                    SummaryCard(product.title) {
                        Label(product.kind,13,color=Muted)
                        Label(tr("প্রকাশিত কমিশন · ","Published commission · ")+product.displayedCommission,15,FontWeight.SemiBold,Pine)
                    }
                }
                item { Label(tr("সাধারণ প্রশ্ন","Frequently asked questions"),18,FontWeight.Bold,Pine) }
                itemsIndexed(view.questions) { index,entry ->
                    var expanded by remember(view,index) { mutableStateOf(false) }
                    SummaryCard(entry.question) {
                        TextButton(onClick={expanded=!expanded}) {
                            Label(if(expanded) tr("উত্তর গুটান","Hide answer") else tr("উত্তর দেখুন","Show answer"),14,color=Pine)
                        }
                        if(expanded) Label(entry.answer,14)
                    }
                }
                item {
                    SummaryCard(tr("অফিসিয়াল প্রোগ্রাম","Official program"),
                        tr("শর্ত বা আবেদন দেখতে অফিসিয়াল প্রোগ্রামের শুরু পাতা ব্যবহার করুন।",
                            "Use the official program landing page for current terms and any application steps.")) {
                        Action(tr("অফিসিয়াল প্রোগ্রাম খুলুন ↗","Open official affiliate page ↗"),Modifier.fillMaxWidth(),
                            onClick={official(StudyRoutes.AFFILIATE)})
                    }
                }
            }
            is EmptySessionAvailability -> {
                item {
                    SummaryCard(view.title) { Label(view.subtitle,14,color=Muted) }
                }
                item {
                    SummaryCard(view.emptyTitle) {
                        Label(view.explanation,15)
                        Label(tr("এই সেশনে সাইটের দেখানো অবস্থা। বুকিং করা হয়নি।",
                            "This is the availability currently shown by the site. No booking was made."),13,color=Muted)
                    }
                }
                item { Label(view.how,18,FontWeight.Bold,Pine) }
                itemsIndexed(view.steps) { index,step ->
                    SummaryCard(tr((index+1).bangla(),(index+1).toString())+" · "+step)
                }
                if(view.browseCourses || view.myCourses) item {
                    SummaryCard(tr("কোর্স দেখুন","Courses")) {
                        if(view.browseCourses) Action(tr("কোর্সগুলো দেখুন","Browse courses"),Modifier.fillMaxWidth(),
                            onClick={navigate(Site.CATALOG)})
                        if(view.myCourses) TextButton(onClick={navigate(Student.MINE)}) {
                            Label(tr("আমার কোর্স","My courses"),15,FontWeight.SemiBold,Pine)
                        }
                    }
                }
                item {
                    TextButton(onClick={official(StudyRoutes.SESSIONS)}) {
                        Label(tr("অফিসিয়াল সেশন পাতা ↗","Open official sessions page ↗"),14,color=Pine)
                    }
                }
            }
            NoScholarshipRequests -> item {
                SummaryCard(tr("কোনো আবেদন নেই","No scholarship requests"),
                    tr("আপনি এখনো কোনো স্কলারশিপের জন্য আবেদন করেননি।","You haven’t applied for a scholarship yet.")) {
                    Label(tr("কী কী স্কলারশিপ আছে দেখতে পারেন। এখান থেকে আবেদন জমা হবে না।",
                        "See the available scholarships. This opens information only, not an application."),14,color=Muted)
                    Action(tr("স্কলারশিপের তথ্য দেখুন","View scholarship options"),Modifier.fillMaxWidth(),
                        onClick={navigate(Site.SCHOLARSHIP_APPLY)})
                }
            }
            is UnverifiedStudentService -> item {
                SummaryCard(tr("সেবার বর্তমান অবস্থা যাচাই করা যায়নি","Current service state is not verified"),
                    tr("এখানে আবেদন, আয় বা বুকিংয়ের অবস্থা অনুমান করা হয় না।",
                        "No application, balance or session availability is inferred from an unfamiliar page.")) {
                    if(StudentServices.allowed(view.url)) Action(tr("অফিসিয়াল পাতা খুলুন ↗","Open official service page ↗"),
                        Modifier.fillMaxWidth(),onClick={official(view.url)})
                }
            }
        }
    }
}
