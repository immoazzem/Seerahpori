package dev.mh.seerahpori

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import dev.mh.seerahpori.GuestPriceMarkup.visible
import dev.mh.seerahpori.GuestPriceMarkup.plain
import dev.mh.seerahpori.GuestPriceMarkup.child
import dev.mh.seerahpori.GuestPriceMarkup.anchor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.nodes.Document

internal data class BundleOrderAmounts(val list:String,val reduction:String,val total:String)
internal object BundleOrderSummary {
    private const val base="বান্ডেলের মূল্য"
    private const val payable="মোট পরিশোধ"
    fun advertised(url:String,d:Document):Boolean {
        if(url!=PublicCampaign.BUNDLE || d.location()!=url) return false
        val a=d.select("main > div.course-layout > aside.course-aside > div.price-card > div.enroll > a.enroll__btn").singleOrNull() ?: return false
        return plain(a)=="এনরোল করুন" && anchor(a,url+"/checkout")
    }
    private fun amount(s:String):Long? {
        if(!s.startsWith("৳")) return null
        val digits=s.drop(1).map { if(it in '০'..'৯') '0'+(it-'০') else it }.joinToString("")
        if(!Regex("(?:0|[1-9][0-9]{0,8}|[1-9][0-9]{0,2}(?:,[0-9]{3}){1,2}|[1-9][0-9]?(?:,[0-9]{2}){1,2},[0-9]{3})").matches(digits)) return null
        return digits.replace(",","").toLongOrNull()
    }
    fun read(bundle:PublicCourseDetail,d:Document):BundleOrderAmounts? {
        val url=bundle.url
        if(!bundle.bundle || !bundle.advertisesBundleSummary || url!=PublicCampaign.BUNDLE || d.location()!=url+"/checkout") return null
        val m=d.select("main.checkout").singleOrNull()?.takeIf(::visible) ?: return null
        if(plain(child(m,"h1.checkout__title"))!="এনরোলমেন্ট সম্পন্ন করুন" ||
            child(m,"a.checkout__back")?.let { anchor(it,url) }!=true) return null
        val g=child(m,"div.checkout__grid") ?: return null
        val card=child(g,"aside.checkout-summary") ?: return null
        if(plain(child(card,"h2.checkout-card__title"))!="অর্ডার সারাংশ") return null
        val product=child(card,"div.checkout-summary__course") ?: return null
        if(plain(child(product,"p.checkout-summary__name"))!=bundle.title) return null
        val rows=child(card,"dl.checkout-summary__rows")?.children() ?: return null
        if(rows.size!=3 || rows.any { it.normalName()!="div" || !visible(it) || it.childrenSize()!=2 }) return null
        val labels=rows.map { plain(child(it,"dt")) ?: return null }
        val values=rows.map { plain(child(it,"dd")) ?: return null }
        if(labels[0]!=base || labels[2]!=payable || !Regex("ছাড়\\s*\\([০-৯0-9]{1,3}%\\)").matches(labels[1]) ||
            !rows[2].hasClass("checkout-summary__total") || child(rows[1],"dd.checkout-summary__discount")==null ||
            !values[1].startsWith("-")) return null
        val original=amount(values[0]) ?: return null
        val off=amount(values[1].drop(1)) ?: return null
        val total=amount(values[2]) ?: return null
        if(off<=0 || total<=0 || original-off!=total || amount(bundle.original)!=original || amount(bundle.price)!=total) return null
        return BundleOrderAmounts(values[0],values[1],values[2])
    }
}

internal val LocalBundleOrderPage=staticCompositionLocalOf<(PublicCourseDetail)->Document> { PublicCourseDetails::bundleOrderPage }

@Composable
internal fun BundleOrderDialog(info:PublicCourseDetail,refresh:(String)->PublicCourseDetail,close:()->Unit) {
    val load=LocalBundleOrderPage.current
    var ready by remember(info) { mutableStateOf(false) }
    var result by remember(info) { mutableStateOf<BundleOrderAmounts?>(null) }
    LaunchedEffect(info) {
        result=try { withContext(Dispatchers.IO) {
            val now=refresh(info.url)
            if(now.url!=info.url || now.title!=info.title || !now.bundle || !now.advertisesBundleSummary ||
                now.price!=info.price || now.original!=info.original) null else BundleOrderSummary.read(now,load(now))
        } } catch(e:CancellationException) { throw e } catch(_:Exception) { null }
        ready=true
    }
    AlertDialog(onDismissRequest=close,title={Label(tr("বান্ডেলের অর্ডার সারাংশ","Bundle order summary"),19)},text={
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Label(info.title,16)
            val amounts=result
            if(!ready) Label(tr("প্রকাশকের মূল্য যাচাই করা হচ্ছে…","Checking the publisher’s prices…"),14)
            else if(amounts==null) Label(tr("বর্তমান মূল্যের হিসাব মিলিয়ে দেখা যায়নি।","The current amounts could not be verified."),14)
            else {
                Label(tr("বান্ডেলের মূল্য: ","Bundle price: ")+amounts.list,14)
                Label(tr("ছাড়: ","Discount: ")+amounts.reduction,14)
                Label(tr("প্রকাশিত মোট: ","Published total: ")+amounts.total,16)
            }
            Label(tr("এটি প্রকাশকের অতিথি পাতার তথ্য। আপনার জন্য চূড়ান্ত মূল্য নয়। কোনো অর্ডার বা পেমেন্ট হবে না।",
                "This is the publisher’s guest summary, not a personal quote. No order or payment is made."),14,color=Muted)
        }
    },confirmButton={TextButton(onClick=close){Label(tr("বন্ধ করুন","Close"),14,color=Pine)}})
}
