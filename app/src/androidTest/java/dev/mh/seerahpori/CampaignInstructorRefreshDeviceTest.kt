package dev.mh.seerahpori

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class CampaignInstructorRefreshDeviceTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun tapRechecksPublicationAndRefreshCannotResurrectAnInFlightObsoleteProfile() {
        fun page(body:String,hasControl:Boolean=true)=Jsoup.parse("<link rel=canonical href='/lp/quran-shikhi'><main><section class=lp-hero><h1 class=lp-hero__title>Campaign</h1><p class=lp-hero__highlight>Intro</p></section>"+
            "<section class=lp-section aria-labelledby=lp-instructor><div class='container lp-narrow'><h2 class=lp-title id=lp-instructor>Staff</h2><ul class=lp-teachers><li class=lp-teacher><div class=lp-teacher__body>"+
            "<h3 class=lp-teacher__name>Teacher</h3><p class=lp-teacher__role>Role</p><p class=lp-teacher__bio>Public excerpt</p>"+
            "<div hidden id='panel'><p class=lp-teacher__bio>$body</p></div>"+
            (if(hasControl)"<button class=lp-more type=button aria-controls=panel aria-expanded=false>আরও পড়ুন</button>" else "")+
            "</div></li></ul></div></section></main>")
        val source=AtomicReference(page("Old body"));val reads=AtomicInteger();val starts=CountDownLatch(1);val release=CountDownLatch(1);val returned=CountDownLatch(1)
        val guides=AtomicInteger()
        ui.setContent {StudyTheme(true){CampaignGuideScreen(load={
            guides.incrementAndGet();PublicCampaign.parse(source.get(),Instant.EPOCH)
        },readInstructor={key->
            val current=source.get()
            if(reads.incrementAndGet()==2){starts.countDown();check(release.await(15,TimeUnit.SECONDS))}
            PublicCampaign.readInstructor(current,key).also { if(starts.count==0L) returned.countDown() }
        },close={})}}
        fun has(tag:String)=ui.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()
        fun await(tag:String)=ui.waitUntil(12000){has(tag)}
        val tag="guide-instructor:Teacher";await(tag);ui.runOnIdle{assertEquals(0,reads.get())}
        source.set(page("Fresh body\n\nSecond fresh paragraph"))
        ui.onNodeWithTag(tag).performClick()
        ui.waitUntil(12000){ui.onAllNodesWithText("Fresh body").fetchSemanticsNodes(atLeastOneRootRequired=false).isNotEmpty()}
        ui.onNodeWithText("Second fresh paragraph").assertExists();ui.onNodeWithText("Old body").assertDoesNotExist()
        ui.onNodeWithTag(tag).performClick();ui.onNodeWithText("Fresh body").assertDoesNotExist()
        source.set(page("Superseded body"));ui.onNodeWithTag(tag).performClick()
        assertTrue(starts.await(8,TimeUnit.SECONDS))
        try {
            source.set(page("Orphan hidden body",false));ui.onNodeWithContentDescription("Refresh").performClick()
            ui.waitUntil(12000){guides.get()>=2 && has("campaign-guide-list") && !has(tag)}
            ui.onNodeWithText("Public excerpt").assertExists()
        } finally {release.countDown()}
        assertTrue(returned.await(8,TimeUnit.SECONDS));ui.waitForIdle()
        ui.onNodeWithText("Superseded body").assertDoesNotExist();ui.onNodeWithText("Orphan hidden body").assertDoesNotExist();ui.onNodeWithTag(tag).assertDoesNotExist()
        // Withdraw between an otherwise fresh guide and a tap, without a manual refresh.
        source.set(page("Before withdrawal"));ui.onNodeWithContentDescription("Refresh").performClick();await(tag)
        source.set(page("No longer published",false));ui.onNodeWithTag(tag).performClick()
        await("guide-instructor-unavailable:Teacher");ui.onNodeWithTag(tag).assertDoesNotExist()
        ui.onNodeWithText("No longer published").assertDoesNotExist();ui.onNodeWithText("Public excerpt").assertExists()
        ui.runOnIdle{assertEquals(3,reads.get());assertEquals(3,guides.get())}
        InstrumentationRegistry.getInstrumentation().sendStatus(2,Bundle().apply {putString("stream",
            "Instructor withdrawal: no detail read during guide load; first tap used revised paragraphs, obsolete in-flight answer discarded on refresh, and a later withdrawn control was refused on tap. Three guide loads and three explicit reads.\n")})
    }
}
