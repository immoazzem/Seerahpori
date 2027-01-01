package dev.mh.seerahpori

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

internal data class FreeBookAmounts(val price:String,val discount:String,val total:String)

internal object FreeBookSummary {
    private val blocked="[hidden],[inert],[aria-hidden=true],[aria-disabled=true],[disabled],template,form,script,style,noscript"
    private fun visible(e:Element)=!e.`is`(blocked) && e.parents().none { it.`is`(blocked) }
    private fun child(e:Element,css:String)=e.children().filter { it.`is`(css) }.singleOrNull()?.takeIf(::visible)
    private fun plain(e:Element?)=e?.takeIf { visible(it) && it.childrenSize()==0 }?.text()?.trim().orEmpty()
    private fun target(url:String):String {
        require(PublicBookRoutes.detail(url)==url)
        return url+"/checkout?format=ebook"
    }
    fun advertised(url:String,g:Element,current:String):Boolean {
        if(current!="ফ্রি" || !g.`is`("div.book-buy") || !visible(g)) return false
        if(plain(child(g,"p.price-card__label"))!="ই-বুক · মূল্য") return false
        val enroll=child(g,"div.enroll") ?: return false
        val a=child(enroll,"a.enroll__btn[href]") ?: return false
        return plain(a)=="ফ্রিতে নিন" && a.attr("href") in setOf(target(url),target(url).removePrefix(Site.ROOT))
    }

    // Only this anonymous GET. No cookie jar, redirects, account API, form or media requests.
    fun load(book:PublicBookDetail):FreeBookAmounts? {
        require(book.prices.count { it.freeSummary }==1)
        val url=target(book.url)
        val r=Jsoup.connect(url).userAgent("Seerahpori Study/0.5 public book catalog")
            .header("Cache-Control","no-cache").header("Accept","text/html").followRedirects(false)
            .timeout(18000).maxBodySize(2*1024*1024).execute()
        check(r.statusCode()==200 && r.url().toExternalForm()==url && r.contentType()?.startsWith("text/html",true)==true)
        return parse(book,r.parse())
    }
    fun parse(book:PublicBookDetail,d:Document):FreeBookAmounts? {
        if(book.prices.count { it.freeSummary }!=1) return null
        val m=d.select("main.checkout").singleOrNull()?.takeIf(::visible) ?: return null
        val back=child(m,"a.checkout__back[href]") ?: return null
        if(PublicBookRoutes.detail(back.attr("href"))!=book.url) return null
        val grid=child(m,"div.checkout__grid") ?: return null
        val aside=child(grid,"aside.checkout-summary[aria-labelledby=book-checkout-summary]") ?: return null
        if(plain(child(aside,"h2#book-checkout-summary"))!="অর্ডারের বিবরণ") return null
        val course=child(aside,"div.checkout-summary__course") ?: return null
        fun one(css:String)=course.select(css).singleOrNull()?.takeIf(::visible)
        if(plain(one("span.checkout-summary__name"))!=book.title ||
            plain(one("span.book-summary__meta")).substringBefore(" ·")!="ই-বুক") return null
        val rows=child(aside,"dl.checkout-summary__rows")?.children() ?: return null
        if(rows.size!=3 || rows.any { it.normalName()!="div" || !visible(it) || it.childrenSize()!=2 }) return null
        val labels=rows.map { plain(child(it,"dt")) }
        if(labels!=listOf("বইয়ের মূল্য","ছাড় (১০০%)","মোট") || !rows[2].hasClass("checkout-summary__total")) return null
        val amounts=rows.map { plain(child(it,"dd")) }
        if(!amounts[0].matches(Regex("৳[০-৯0-9]+")) || amounts[1]!="-"+amounts[0] || amounts[2]!="ফ্রি") return null
        return FreeBookAmounts(amounts[0],amounts[1],amounts[2])
    }
}

internal val LocalFreeBookSummary = staticCompositionLocalOf<(PublicBookDetail)->FreeBookAmounts?> { FreeBookSummary::load }

@Composable
internal fun FreeBookSummaryDialog(book:PublicBookDetail,close:()->Unit) {
    val load=LocalFreeBookSummary.current
    var pending by remember(book) { mutableStateOf(true) }
    var amounts by remember(book) { mutableStateOf<FreeBookAmounts?>(null) }
    LaunchedEffect(book) {
        amounts=try { withContext(Dispatchers.IO) { load(book) } } catch(e:CancellationException) { throw e } catch(_:Exception) { null }
        pending=false
    }
    AlertDialog(onDismissRequest=close,title={Label(tr("বিনামূল্যের ই-বুকের মূল্যবিবরণী","Free e-book price breakdown"),19)},text={
        Column {
            Label(book.title,16)
            val a=amounts
            if(pending) Label(tr("মূল্য যাচাই করা হচ্ছে…","Checking the price…"),14)
            else if(a==null) Label(tr("এই সংস্করণের বিনামূল্যের মূল্য এখন নিশ্চিত করা যায়নি।","The free price for this edition could not be verified."),14)
            else {
                Label(tr("বইয়ের মূল্য: ","Book price: ")+a.price,15)
                Label(tr("ছাড়: ","Discount: ")+a.discount,15)
                Label(tr("প্রকাশিত মোট: ","Published total: ")+a.total,16)
            }
            Label(tr("এটি শুধু মূল্য দেখায়। কোনো বই নেওয়া হয়নি বা অ্যাকাউন্টে যোগ করা হয়নি।",
                "This is a price preview. No book has been claimed or added to an account."),14)
        }
    },confirmButton={TextButton(onClick=close){Label(tr("বন্ধ করুন","Close"),14,color=Pine)}})
}
