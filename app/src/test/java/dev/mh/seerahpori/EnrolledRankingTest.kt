package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class EnrolledRankingTest {
    @Test fun unrecognizedCannotBecomeAnEmptyLeaderboard() {
        assertThrows(IllegalStateException::class.java) { StudyPages.ranking(Jsoup.parse("<main class=dash><div class=lb>Changed layout</div></main>")) }
    }
    @Test fun linksCannotJumpAcrossCoursesWithinAPeriodSet() {
        val d=RankFixture.doc()
        d.select("a.lb-tab").last()!!.attr("href",RankFixture.path.replace("fixture-course","second-course")+"&period=all")
        assertThrows(IllegalStateException::class.java) { StudyPages.ranking(d) }
    }
    @Test fun missingOrConflictingActivePeriodIsNotGuessed() {
        listOf(false,true).forEach { both->
            val d=RankFixture.doc()
            if(both) d.select("a.lb-tab").last()!!.addClass("is-active") else d.select("a.lb-tab").removeClass("is-active")
            assertThrows(IllegalStateException::class.java) { StudyPages.ranking(d) }
        }
    }
    @Test fun returnControlMustLeadToQuizOverviewNotAttemptOrLesson() {
        val d=RankFixture.doc()
        d.select(".lb-unranked a").attr("href",QuizFixture.first)
        assertThrows(IllegalStateException::class.java) { StudyPages.ranking(d) }
    }

    private val a=Library(LibraryState.Ready,listOf(Enrollment("Fixture",Site.ROOT+QuizFixture.first,"",0,0)))
    private val initial=Site.ROOT+RankFixture.path

    @Test fun allThreePeriodsAreProviderSelectedAndKeepExplicitOverviewLink() {
        listOf("month","six","all").forEachIndexed { index,period ->
            val url=initial+"&period="+period
            val ranking=EnrolledRanking.load(url,a,{true}) { assertEquals(url,it); RankFixture.doc(period) }
            assertNotNull(ranking)
            with(ranking!!) {
                assertEquals(index,active)
                assertEquals(RankFixture.summary,summary)
                assertEquals(RankFixture.stage(period),description)
                assertEquals("কুইজ দিন",quizLabel)
                assertEquals("Fixture learner has no rank.",own)
                assertEquals(listOf("1","2","3"),podium.map { it.place })
                assertEquals("পুরো তালিকা",listTitle)
                assertEquals(listOf("Fictional 4"),rows.map { it.name })
            }
        }
        // A provider-selected period on a bare route must not be guessed as the first tab.
        val base=EnrolledRanking.load(StudyRoutes.RANKS,a,{true}) { RankFixture.doc("six") }!!
        assertEquals(1,base.active)
    }
    @Test fun unentitledOrNonOverviewRequestsNeverRead() {
        val none=Library(LibraryState.Ready)
        val forbidden:(String)->org.jsoup.nodes.Document={fail("unapproved read");RankFixture.doc()}
        assertNull(EnrolledRanking.load(StudyRoutes.RANKS,none,{true},forbidden))
        assertNull(EnrolledRanking.load(initial.replace("fixture-course","different"),a,{true},forbidden))
        assertNull(EnrolledRanking.load(StudyRoutes.QUIZZES,a,{true},forbidden))
        assertThrows(SignInNeeded::class.java) { EnrolledRanking.load(initial,Library(LibraryState.SignedOut),{true},forbidden) }
        assertThrows(SignInNeeded::class.java) { EnrolledRanking.load(initial,a,{false},forbidden) }
    }
    @Test fun responseCannotChangeCourseOrClaimWrongExplicitPeriod() {
        val otherDoc=RankFixture.doc().also { d -> d.select("a.lb-tab").forEach {
            it.attr("href",it.attr("href").replace("fixture-course","different"))
        } }
        assertNull(EnrolledRanking.load(StudyRoutes.RANKS,a,{true}) {otherDoc})
        assertNull(EnrolledRanking.load(initial+"&period=all",a,{true}) {RankFixture.doc("month")})
        assertThrows(SignInNeeded::class.java) { EnrolledRanking.load(initial,a,{true}) { Jsoup.parse("<h1 id=login-page-title>Sign in</h1>") } }
    }
    @Test fun lateAccountResponseNeverReachesRenderer() {
        var current=true; var reads=0
        assertThrows(SignInNeeded::class.java) { EnrolledRanking.load(initial,a,{current}) {
            reads++;current=false;RankFixture.doc()
        } }
        assertEquals(1,reads)
    }
    @Test fun unknownControlsOrHiddenRankingNeverProduceUsableRows() {
        listOf<(org.jsoup.nodes.Document)->Unit>(
            { it.selectFirst("nav.lb-tabs")!!.append("<a href='/anything'>More</a>") },
            { it.selectFirst(".lb-stage")!!.attr("hidden","") },
            { it.selectFirst(".lb-row__name")!!.text("") },
            { it.selectFirst(".lb-unranked")!!.append("<form></form>") },
            { it.selectFirst(".lb-unranked a")!!.attr("href","https://other.invalid/dashboard/quizzes") },
            { it.selectFirst(".lb-card")!!.append("<a href='/logout'>Exit</a>") }
        ).forEach { alter->
            assertNull(EnrolledRanking.load(initial,a,{true}) { RankFixture.doc().also(alter) })
        }
    }
}
