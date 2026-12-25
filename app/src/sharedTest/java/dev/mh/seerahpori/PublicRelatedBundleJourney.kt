package dev.mh.seerahpori

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.jsoup.Jsoup

/** Use the actual Home, category, course, nested bundle and platform Back handlers. */
internal fun ComposeContentTestRule.checkPublicRelatedBundleJourney(systemBack:()->Unit) {
    val root=Site.CATALOG
    val category=root+"?category=category-112233"
    val origin=root+"/sample-course"
    val target=PublicCampaign.BUNDLE
    val listed=AtomicBoolean(true)
    val advertise=AtomicBoolean(true)
    val couponVisible=AtomicBoolean(true)
    val courseCouponVisible=AtomicBoolean(true)
    val fetches=CopyOnWriteArrayList<String>()
    val rootReads=AtomicInteger()
    val external=CopyOnWriteArrayList<String>()
    val menu=listOf(PublicCourseFilter(root,"All",1),PublicCourseFilter(category,"History",1))
    fun card(u:String,t:String,b:Boolean=false)=PublicCourse(u,t,"","","","",b,"")
    setContent { StudyTheme(true) {
        Shell(emptyList(),null,false,Library(LibraryState.SignedOut),{},{external.add(it)},{},{_,_->},{},
            loadPublicCourseList={ u ->
                check(u==root || u==category)
                if(u==root) rootReads.incrementAndGet()
                PublicCourseIndex(listOf(card(origin,"Sample history course")) +
                    if(u==root && listed.get()) listOf(card(target,"A separate bundle",true)) else emptyList(),menu)
            },loadPublicCourseDetail={ u ->
                fetches.add(u)
                when(u) {
                    origin -> PublicCourseDetails.parse(u,Jsoup.parse("""
                        <main><h1 class="course-head__title">Sample history course</h1>
                        <aside class="course-aside"><div class="price-card">
                        <b class="price-card__final">Course fee today</b><del class="price-card__original">List fee</del>
                        <p class="price-card__save">Published saving</p><div class="enroll">
                        <a href="/checkout/provider">Enroll</a><div class="enroll__coupon">
                        <button type="button" class="coupon__toggle coupon--compact"><svg aria-hidden="true"><path d="M0 0h8"/></svg>কুপন কোড আছে?</button>
                        </div></div></div></aside></main>""").apply {
                            if(!courseCouponVisible.get()) select("button.coupon__toggle").remove()
                        }).copy(relatedBundle=if(advertise.get()) target else null,
                            modules=(1..8).map { PublicModule("Part "+it,"",emptyList()) })
                    target -> { check(listed.get()); PublicCourseDetails.parse(u,Jsoup.parse("""
                        <main><div class="course-main">
                        <header class="course-head"><h1 class="course-head__title">Bundle contents checked</h1></header>
                        <section class="course-block" aria-labelledby="about-heading">
                        <h2 class="course-block__title" id="about-heading">About this collection</h2>
                        <p class="course-block__text">A publisher's note about the collection.</p>
                        <p class="course-block__text">A second paragraph, without extra terms.</p></section>
                        <section class="course-block" aria-labelledby="includes-heading">
                        <h2 class="course-block__title" id="includes-heading">Inside this collection</h2>
                        <p class="course-block__text">A course and companion reading.</p>
                        <a class="bundle-course__link" href="/lp/quran-shikhi"><span class="bundle-course__title">Campaign terms</span></a>
                        </section></div>
                        <aside class="course-aside"><div class="price-card"><b class="price-card__final">Distinct bundle price</b>
                          <div class="enroll"><a href="/not-a-native-destination">Enrollment</a><div class="enroll__coupon">
                          <button type="button" class="coupon__toggle coupon--compact"><svg aria-hidden="true" viewBox="0 0 10 10"><path d="M0 0h8v8z"/></svg>কুপন কোড আছে?</button></div></div>
                        </div></aside></main>""").apply { if(!couponVisible.get()) select("button.coupon__toggle").remove() }) }
                    else -> error("Unexpected detail")
                }
            })
    } }
    fun t(s:String)=onNodeWithTag(s)
    fun waitTag(s:String)=waitUntil(15000){onAllNodesWithTag(s).fetchSemanticsNodes().isNotEmpty()}
    fun waitText(s:String)=waitUntil(15000){onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty()}
    fun back()=onNodeWithContentDescription("Back").performClick()
    val related=hasText("View bundle details") or hasText("Official bundle ↗")
    fun follow() {
        waitTag("public-course-detail")
        t("public-course-detail").performScrollToNode(related)
        onNode(related).performClick()
    }
    t("home-list").performScrollToNode(hasText("All courses"))
    onNodeWithText("All courses").performClick(); waitTag("public-course-search")
    t("public-course-search").performTextInput("history")
    t("course-filter-category-112233").performClick(); waitText("Sample history course")
    t("public-course-search").performTextInput("Sample")
    onNodeWithText("View details").performClick(); waitTag("public-course-detail")
    t("public-course-detail").performScrollToNode(hasText("Course fee today"))
    onNodeWithText("Course fee today").assertIsDisplayed()
    t("public-course-detail").performScrollToNode(hasTestTag("course-coupon-notice"))
    t("course-coupon-notice").assertIsDisplayed()
    t("bundle-coupon-notice").assertDoesNotExist()
    runOnIdle { assertTrue(external.isEmpty()) }
    t("public-course-detail").performScrollToNode(hasTestTag("coupon-official-course"))
    t("coupon-official-course").performClick()
    runOnIdle { assertEquals(listOf(origin),external.toList()); external.clear() }
    courseCouponVisible.set(false); onNodeWithContentDescription("Refresh").performClick()
    waitText("Sample history course")
    t("public-course-detail").performScrollToNode(hasText("Open official page ↗"))
    onNodeWithText("Open official page ↗").assertIsDisplayed()
    t("course-coupon-notice").assertDoesNotExist(); t("coupon-official-course").assertDoesNotExist()
    runOnIdle { assertTrue(external.isEmpty()) }
    follow()
    waitText("Bundle contents checked")
    for(line in listOf("About this collection","A publisher's note about the collection.",
            "A second paragraph, without extra terms.","Inside this collection","A course and companion reading.")) {
        t("public-course-detail").performScrollToNode(hasText(line))
        onNodeWithText(line).assertIsDisplayed()
    }
    t("public-course-detail").performScrollToNode(hasText("Distinct bundle price"))
    onNodeWithText("Distinct bundle price").assertIsDisplayed()
    // Read-only: no speculative price, code input or navigation merely from viewing the notice.
    t("public-course-detail").performScrollToNode(hasTestTag("bundle-coupon-notice"))
    t("bundle-coupon-notice").assertIsDisplayed()
    runOnIdle { assertTrue(external.isEmpty()) }
    t("public-course-detail").performScrollToNode(hasTestTag("coupon-official-bundle"))
    t("coupon-official-bundle").performClick()
    runOnIdle { assertEquals(listOf(target),external.toList()); external.clear() }
    t("public-course-detail").performScrollToNode(hasTestTag("view-campaign"))
    t("view-campaign").assertIsDisplayed()
    runOnIdle { assertTrue(rootReads.get()>=2); assertEquals(1,fetches.count{it==target}); assertTrue(external.isEmpty()); systemBack() }
    waitTag("public-course-detail"); onNode(related).assertIsDisplayed()
    listed.set(false); follow()
    waitText("This bundle is no longer listed")
    runOnIdle { assertEquals(1,fetches.count{it==target}); assertTrue(external.isEmpty()) }
    t("related-bundle-official-course").performClick()
    runOnIdle { assertEquals(listOf(origin),external.toList()) }
    listed.set(true); couponVisible.set(false); onNodeWithContentDescription("Refresh").performClick(); waitText("Bundle contents checked")
    t("public-course-detail").performScrollToNode(hasText("Open official page ↗"))
    onNodeWithText("Open official page ↗").assertIsDisplayed(); t("bundle-coupon-notice").assertDoesNotExist()
    t("coupon-official-bundle").assertDoesNotExist()
    runOnIdle { assertEquals(2,fetches.count{it==target}); assertEquals(listOf(origin),external.toList()) }
    advertise.set(false); onNodeWithContentDescription("Refresh").performClick()
    waitText("This course no longer links to that bundle")
    runOnIdle { assertEquals(2,fetches.count{it==target}) }
    back(); waitTag("public-course-detail"); back(); waitTag("public-course-search")
    t("course-filter-category-112233").assertIsSelected(); t("public-course-search").assertTextContains("Sample")
    runOnIdle { systemBack() }; waitText("Sample history course")
    t("course-filter-all").assertIsSelected(); t("public-course-search").assertTextContains("history")
    back(); waitTag("home-list")
}
