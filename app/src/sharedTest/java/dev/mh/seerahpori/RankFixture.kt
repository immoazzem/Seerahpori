package dev.mh.seerahpori

import org.jsoup.Jsoup

/** Fabricated labels, names, scores and slug. Not a saved account response. */
internal object RankFixture {
    const val path="/dashboard/leaderboard?course=fixture-course"
    const val summary="Synthetic leaderboard introduction."
    fun stage(period:String)="Synthetic course and period: "+period
    fun doc(period:String="month")=Jsoup.parse("""<main class="dash"><header class="my-courses__head"><div>
        <h1 class="my-courses__title">লিডারবোর্ড</h1><p class="my-courses__subtitle">$summary</p></div></header>
        <div class="lb"><div class="lb-stage"><header class="lb-stage__head"><div><h2 class="lb-stage__title">Fixture leaderboard</h2>
        <p class="lb-stage__sub">${stage(period)}</p></div><nav class="lb-tabs">${listOf("month" to "এই মাস","six" to "গত ৬ মাস","all" to "সর্বকাল").joinToString("") { (id,text)->"""<a class="lb-tab ${if(id==period) "is-active" else ""}" href="$path&amp;period=$id">$text</a>""" }}</nav></header>
        <ol class="lb-podium">${listOf(2,1,3).joinToString("") { n->"""<li class="lb-podium__spot lb-podium__spot--$n"><span class="lb-podium__name">Fictional $n</span><span class="lb-podium__points">৯ পয়েন্ট</span><span class="lb-podium__quizzes">২ কুইজ</span></li>""" }}</ol></div>
        <div class="lb-unranked"><p>Fixture learner has no rank.</p><a class="btn btn--primary" href="/dashboard/quizzes">কুইজ দিন</a></div>
        <section class="lb-card"><h3 class="lb-card__title">পুরো তালিকা</h3><ol class="lb-list"><li class="lb-row"><span class="lb-row__rank">৪</span>
        <span class="lb-row__who"><span class="lb-row__name">Fictional 4</span><span class="lb-row__meta">Fixture detail</span></span>
        <span class="lb-row__points">৫</span></li></ol></section><p class="lb-rule">Fixture rules.</p></div></main>""")
}
