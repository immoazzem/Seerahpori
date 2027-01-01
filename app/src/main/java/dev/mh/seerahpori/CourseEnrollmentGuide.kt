package dev.mh.seerahpori

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** Strictly a reader: never inspect form values, contact details, payment totals or form targets. */
internal object CourseEnrollmentGuide {
    const val phone="এই নম্বর দিয়েই পরে লগইন করে কোর্সটি পাবেন। এই নম্বরে আগে থেকে অ্যাকাউন্ট থাকলে কোর্সটি সেখানেই যোগ হবে।"
    const val abroad="প্রবাসী বা বাংলাদেশের বাইরে থাকলে ইমেইলটি অবশ্যই দিন, ওটা দিয়েই লগইন করবেন।"

    private fun visible(e:Element)=(sequenceOf(e)+e.parents().asSequence()).none { n ->
        val style=n.attr("style").lowercase().replace(Regex("\\s+"),"")
        n.normalName() in setOf("template","script","noscript","style") || n.hasAttr("hidden") || n.hasAttr("disabled") ||
            n.hasAttr("inert") || n.attr("aria-hidden").equals("true",true) || n.attr("aria-disabled").equals("true",true) ||
            "display:none" in style || "visibility:hidden" in style
    }
    private fun child(e:Element,css:String)=e.children().filter { it.`is`(css) }.singleOrNull()?.takeIf(::visible)
    private fun plain(e:Element?)=e?.takeIf { it.childrenSize()==0 && visible(it) }?.ownText()?.trim()
    private fun anchor(e:Element,expected:String)=e.hasAttr("href") && !e.hasAttr("onclick") && !e.hasAttr("download") &&
        e.attr("href") in setOf(expected,expected.removePrefix(Site.ROOT))

    fun advertised(url:String,d:Document):Boolean {
        if(PublicCourseRoutes.detail(url)!=url || !url.startsWith(Site.CATALOG+"/") || d.location()!=url) return false
        val a=d.select("main > div.course-layout > aside.course-aside > div.price-card > div.enroll > a.enroll__btn").singleOrNull() ?: return false
        return plain(a)=="এনরোল করুন" && anchor(a,url+"/checkout")
    }

    fun confirmed(course:PublicCourseDetail,d:Document):Boolean {
        if(course.bundle || !course.advertisesAccessGuide || PublicCourseRoutes.detail(course.url)!=course.url ||
            !course.url.startsWith(Site.CATALOG+"/") || d.location()!=course.url+"/checkout") return false
        val m=d.select("main.checkout").singleOrNull()?.takeIf(::visible) ?: return false
        if(plain(child(m,"h1.checkout__title"))!="এনরোলমেন্ট সম্পন্ন করুন") return false
        if(child(m,"a.checkout__back")?.let { anchor(it,course.url) }!=true) return false
        val grid=child(m,"div.checkout__grid") ?: return false
        val summary=child(grid,"aside.checkout-summary") ?: return false
        val product=child(summary,"div.checkout-summary__course") ?: return false
        if(plain(child(product,"p.checkout-summary__name"))!=course.title) return false
        val card=child(grid,"section.checkout-card") ?: return false
        if(plain(child(card,"h2.checkout-card__title"))!="আপনার তথ্য") return false
        val form=child(card,"form.checkout-form") ?: return false
        val fields=form.children().filter { it.`is`("div.checkout-field") }
        if(fields.size!=3 || fields.map { plain(child(it,"label.checkout-field__label")) }!=listOf("আপনার নাম","মোবাইল নম্বর","ইমেইল")) return false
        return fields[1].hasClass("phone-field") && plain(child(fields[1],"p.checkout-field__hint"))==phone &&
            plain(child(fields[2],"p.checkout-field__hint"))==abroad
    }
}

internal val LocalEnrollmentGuidePage=staticCompositionLocalOf<(PublicCourseDetail)->Document> { PublicCourseDetails::guestEnrollmentPage }

@Composable
internal fun EnrollmentAccessDialog(info:PublicCourseDetail,refresh:(String)->PublicCourseDetail,close:()->Unit) {
    val read=LocalEnrollmentGuidePage.current
    var confirmed by remember(info) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(info) {
        confirmed=try { withContext(Dispatchers.IO) {
            val current=refresh(info.url)
            current.url==info.url && current.title==info.title && !current.bundle && current.advertisesAccessGuide &&
                CourseEnrollmentGuide.confirmed(current,read(current))
        } } catch(e:CancellationException) { throw e } catch(_:Exception) { false }
    }
    AlertDialog(onDismissRequest=close,title={Label(tr("ভর্তির আগে অ্যাকাউন্টের তথ্য","Account access before enrollment"),19)},text={
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Label(info.title,16)
            when(confirmed) {
                null -> Label(tr("প্রকাশকের নির্দেশনা যাচাই করা হচ্ছে…","Checking the publisher’s instructions…"),14)
                false -> Label(tr("এই কোর্সের বর্তমান নির্দেশনা যাচাই করা যায়নি।","The current instructions for this course could not be verified."),14)
                true -> {
                    Label(tr("অফিসিয়াল সাইটে আপনার নাম, মোবাইল নম্বর ও ইমেইলের ঘর আছে।","The official site has fields for your name, mobile number and email."),14)
                    Label(tr(CourseEnrollmentGuide.phone,"Use your mobile number to sign in later. If an account already uses that number, the course is added to that account."),14)
                    Label(tr(CourseEnrollmentGuide.abroad,"Outside Bangladesh, the publisher asks you to provide your email and use it to sign in."),14)
                }
            }
            Label(tr("এখানে কোনো তথ্য দিতে হবে না। এতে ভর্তি বা পেমেন্ট হয় না।","No details are entered here. This does not enroll you or start payment."),14,color=Muted)
        }
    },confirmButton={TextButton(onClick=close){Label(tr("বন্ধ করুন","Close"),14,color=Pine)}})
}
