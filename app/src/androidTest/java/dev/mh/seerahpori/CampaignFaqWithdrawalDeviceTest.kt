package dev.mh.seerahpori

import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/** No ComposeTestRule or test-frame clock. Install the content on the actual Activity main
 * looper and interact through Android's accessibility bridge while normal frames run. */
@RunWith(AndroidJUnit4::class)
class CampaignFaqWithdrawalDeviceTest {
    private val inst=InstrumentationRegistry.getInstrumentation()
    private val pkg="dev.mh.seerahpori"
    private fun log(s:String)=inst.sendStatus(2,Bundle().apply {putString("stream",s+"\n")})
    private fun visible():List<AccessibilityNodeInfo> {
        val root=inst.uiAutomation.rootInActiveWindow ?: return emptyList()
        if(root.packageName?.toString()!=pkg)return emptyList()
        val result=mutableListOf<AccessibilityNodeInfo>()
        fun visit(node:AccessibilityNodeInfo) {
            if(node.isVisibleToUser) result.add(node)
            for(i in 0 until node.childCount) node.getChild(i)?.let(::visit)
        }
        visit(root);return result
    }
    private fun normalize(s:String)=s.trim().replace(Regex("\\s+")," ")
    private fun find(label:String)=visible().firstOrNull { n->
        n.text?.toString()?.let(::normalize)==normalize(label) || n.contentDescription?.toString()?.let(::normalize)==normalize(label)
    }
    private fun await(label:String,ms:Long=10000):AccessibilityNodeInfo {
        val deadline=SystemClock.elapsedRealtime()+ms
        while(SystemClock.elapsedRealtime()<deadline) { find(label)?.let {return it};SystemClock.sleep(120) }
        throw AssertionError("Missing visible native text or action: "+label)
    }
    private fun click(label:String) {
        var n:AccessibilityNodeInfo?=await(label)
        repeat(6) {
            val target=n ?: throw AssertionError("No clickable ancestor: "+label)
            if(target.actionList.any {it.id==AccessibilityNodeInfo.ACTION_CLICK}) {
                assertTrue("Native click "+label,target.performAction(AccessibilityNodeInfo.ACTION_CLICK));return
            }
            n=target.parent
        }
        error("No native click for "+label)
    }
    private fun scroll(forward:Boolean):Boolean {
        val action=if(forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        val container=visible().firstOrNull {n->n.isScrollable && n.actionList.any {it.id==action}} ?: return false
        val did=container.performAction(action)
        if(did) SystemClock.sleep(400)
        return did
    }
    private fun witness(phase:String) {
        val root=inst.uiAutomation.rootInActiveWindow
        val nodes=visible();val labels=nodes.flatMap { listOfNotNull(it.text?.toString(),it.contentDescription?.toString()) }
        log("FAQ_FIXTURE phase="+phase+" root="+root?.packageName+" nodes="+nodes.size+" marks="+
            labels.filter {it.startsWith("Sample question") || it.startsWith("Sample answer") || it.startsWith("Revised public")}.joinToString("|"))
    }
    private fun beginning() {
        repeat(16) {if(!scroll(false))return}
        throw AssertionError("Scrollable did not reach beginning")
    }
    private fun seek(label:String):AccessibilityNodeInfo {
        beginning()
        repeat(16) {
            find(label)?.let {return it}
            if(!scroll(true))return await(label,1000)
        }
        throw AssertionError("Did not find label after bounded scroll: "+label)
    }
    private fun verifyAbsentThroughout(vararg labels:String) {
        beginning()
        repeat(16) {
            val nodes=visible()
            assertTrue("Actual app has a nonempty accessible tree",nodes.isNotEmpty())
            assertTrue("Native preview does not contain editable fields",nodes.none {it.isEditable})
            for(label in labels)assertNull("Stale FAQ: "+label,find(label))
            if(!scroll(true))return
        }
        throw AssertionError("Scrollable did not reach end")
    }
    @Test fun refreshRemovesWithdrawnFaqWithoutRemovingIndependentCountPlan() {
        val mode=AtomicReference("listed")
        val detailReads=AtomicInteger()
        val shelfReads=AtomicInteger()
        val c=CampaignFaqFixture.choice()
        val thirdParsed=CountDownLatch(1)
        val releaseThird=CountDownLatch(1)
        val completed=AtomicInteger()
        fun counters(n:Int) {
            assertEquals("shelf reads",n,shelfReads.get())
            assertEquals("detail reads",n,detailReads.get())
            assertEquals("parsed plans released",n,completed.get())
        }
        fun detail():org.jsoup.nodes.Document {
            val m=CampaignFaqFixture.main()
            when(mode.get()) {
                "changed" -> {m.select(".faq__answer").first()!!.text("Revised public answer A");m.select("details").last()!!.remove()}
                "withdrawn" -> m.select(".faq").remove()
            }
            val path=c.url.removePrefix(Site.ROOT)
            val doc=Jsoup.parse("""<head><link rel="canonical" href="$path"></head><main><section id="course"><div class="ssp-course__card"><h3>Sample</h3></div></section><div id="give"><div class="pkg-list" role="group">"""+
                listOf(1,5,10,25,50,100).joinToString("") { n->"""<button class="pkg" type="button" aria-pressed="${n==1}"><span class="pkg__people">$n জন</span><span class="pkg__price">৳${17*n}</span></button>"""}+
                """</div><dl class="pkg-sum"><div><dt>একজনের জন্য আপনার অংশ</dt><dd>৳17</dd></div><div><dt>কতজন</dt><dd>1 জন</dd></div><div><dt>সীরাহ পড়ি দেবে</dt><dd>৳23</dd></div><div class="pkg-sum__total"><dt>আপনি দেবেন</dt><dd>৳17<small>≈ $1</small></dd></div></dl></div></main>""",c.url)
            doc.select("main").single().append(m.html());return doc
        }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario->
            scenario.onActivity { activity ->
                assertEquals(Looper.getMainLooper(),Looper.myLooper())
                assertEquals(pkg,activity.packageName)
                log("FAQ_CONTROL main looper and real component Activity verified; no Compose test-frame clock")
                activity.setContent { StudyTheme(true) { CampaignCountPage(c,{}) {
                    CampaignCounts.load(c,
                        {shelfReads.incrementAndGet();DiscoveryInfo(Site.SCHOLARSHIP,"","",listOf(DiscoveryCard(c.title,"",campaign=c)),emptyList())},
                        {url -> require(url==c.url);detailReads.incrementAndGet();detail()}).also { plan->
                        if(mode.get()=="withdrawn") {
                            check(plan.faq==null && plan.totals(1)==(17L to 23L))
                            check(Looper.myLooper()!=Looper.getMainLooper())
                            thirdParsed.countDown()
                            check(releaseThird.await(25,TimeUnit.SECONDS))
                        }
                        completed.incrementAndGet()
                    }
                } } }
            }
            await("Scholarship shares");await("Sample");seek("Your share: ৳17")
            seek("Sample answer A");counters(1)
            mode.set("changed");click("Refresh")
            seek("Revised public answer A");counters(2)
            seek("5");click("5");seek("Your share: ৳85")
            log("GEN_2 distinct pre-refresh user selection: five learners, ৳85; reads 2/2")
            mode.set("withdrawn");click("Refresh")
            try {
                assertTrue("third parse completed",thirdParsed.await(15,TimeUnit.SECONDS))
                assertEquals(3,detailReads.get());assertEquals(3,shelfReads.get())
                assertEquals(2,completed.get())
                val until=SystemClock.elapsedRealtime()+10000
                var loading=false
                while(SystemClock.elapsedRealtime()<until) {
                    val nodes=visible()
                    loading=find("Scholarship shares")!=null && find("Refresh")!=null && nodes.none {it.isScrollable} &&
                        find("Sample")==null && find("Your share: ৳85")==null
                    if(loading) break
                    SystemClock.sleep(100)
                }
                assertTrue("A real loading window replaced the old list while only third parsed plan was held",loading)
                log("GEN_3 held identified parsed result, FAQ=null and total=17; reads 3/3; visible native loading frame replaced generation 2")
            } finally { releaseThird.countDown() }
            await("Sample");seek("Your share: ৳17");counters(3)
            log("GEN_3 completed; visible reset 85 -> 17, scrollable list restored, reads=3/3; scanning only now")
            verifyAbsentThroughout("দাতাদের সাধারণ প্রশ্ন","Sample question A +","Sample question A −","Sample answer A","Revised public answer A","Sample question B +","Sample question B −","Sample answer B","Your share: ৳85")
            seek("Your share: ৳17");counters(3)
            log("FAQ_CONTROL withdrawn response: complete list scan found no FAQ; count still present; exactly three shelf/detail reads")
        }
    }
}
