package dev.mh.seerahpori

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** No polling or network request as the timer runs. An expired or contradictory promotion no
 * longer advertises the last fee, an old price or a saving; the official page remains available. */
@Composable
internal fun OrdinaryCourseFeeDisplay(info:PublicCourseDetail) {
    val window=info.offerWindow.takeUnless { info.bundle }
    if(window==null) {
        PublishedCourseNumbers(info)
        return
    }
    val owner=LocalActivity.current as? LifecycleOwner
    var visible by remember(owner) { mutableStateOf(owner?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) ?: true) }
    var now by remember(window) { mutableStateOf(window.now()) }
    DisposableEffect(owner,window) {
        val observer=LifecycleEventObserver { _,event -> when(event) {
            Lifecycle.Event.ON_START,Lifecycle.Event.ON_RESUME -> { now=window.now();visible=true }
            Lifecycle.Event.ON_STOP -> visible=false
            else -> Unit
        } }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }
    val end=window.end
    LaunchedEffect(window,visible) {
        if(!visible || end==null) return@LaunchedEffect
        while(true) {
            now=window.now()
            if(now>=end) break
            val ms=Duration.between(now,end).toMillis().coerceAtLeast(1L)
            // Full minutes change at that boundary; below a minute only expiry matters.
            delay(if(ms<60_000) ms else minOf(ms,ms%60_000+1))
        }
    }
    val state=window.state(now)
    if(state==CourseOfferState.LISTED) PublishedCourseNumbers(info)
    if(end!=null) {
        val en=Lang.current
        val date=remember(end,en) {
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm:ss",if(en) Locale.ENGLISH else Locale.forLanguageTag("bn-BD"))
                .withZone(ZoneId.of("Asia/Dhaka")).format(end)
        }
        Label(tr("প্রকাশিত শেষ সময় (বাংলাদেশ): ","Offer ends (Bangladesh time): ")+date,14,
            modifier=Modifier.testTag("course-offer-deadline"))
    }
    when(state) {
        CourseOfferState.LISTED -> {
            val minutes=Duration.between(now,end).toMinutes()
            val text=if(minutes==0L) tr("এক মিনিটেরও কম বাকি","Less than a minute left")
            else {
                val days=(minutes/1440).toInt()
                val hours=((minutes%1440)/60).toInt()
                val mins=(minutes%60).toInt()
                val bn=listOfNotNull(if(days>0) days.bangla()+" দিন" else null,if(hours>0) hours.bangla()+" ঘণ্টা" else null,mins.bangla()+" মিনিট").joinToString(" ")
                val en=listOfNotNull(if(days>0) days.toString()+"d" else null,if(hours>0) hours.toString()+"h" else null,mins.toString()+"m").joinToString(" ")
                tr("বাকি: "+bn,"Time left: "+en)
            }
            Label(text,14,modifier=Modifier.testTag("course-offer-left"))
        }
        CourseOfferState.EXPIRED -> Label(tr("অফারের সময় শেষ। এখন কত দাম, অফিসিয়াল কোর্স পাতায় দেখুন।",
            "This offer has ended. Check the official course page for the current price."),14,modifier=Modifier.testTag("course-offer-expired"))
        CourseOfferState.UNVERIFIED -> Label(tr("অফারের শেষ সময় আর দাম যাচাই করা যায়নি। অফিসিয়াল কোর্স পাতায় দেখুন।",
            "The offer window and price could not be verified. Check the official course page."),14,modifier=Modifier.testTag("course-offer-unverified"))
    }
}

@Composable
private fun PublishedCourseNumbers(info:PublicCourseDetail) {
    if(info.price.isNotBlank()) Label(info.price,22,FontWeight.Bold,Pine)
    else Label(tr("মূল্য সাইটে দেখুন","Check price on site"),14,color=Muted)
    if(info.original.isNotBlank()) Label(tr("আগের মূল্য · ","Previous price · ")+info.original,13,color=Muted)
    if(info.savings.isNotBlank()) Label(info.savings,13,color=Pine)
}
