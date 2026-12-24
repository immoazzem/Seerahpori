package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/** Invented labels, counts, slugs and UUIDs only. No provider HTML, account data or quiz content. */
internal object QuizFixture {
    const val slug = "fixture-course"
    const val first = "/learn/fixture-course/00000000-0000-4000-8000-000000000001"
    const val second = "/learn/fixture-course/00000000-0000-4000-8000-000000000002"
    const val summary = "Fixture summary: 2 quizzes; 3 questions per attempt."
    const val progress = "২টির মধ্যে ০টি কুইজ দেওয়া হয়েছে"
    fun row(n:String,url:String,title:String) = """<li><a class="mq-item" href="$url">
        <span class="mq-item__no">$n</span><span class="mq-item__body"><span class="mq-item__title">$title</span></span>
        <span class="mq-item__start">কুইজ দিন</span></a></li>"""
    fun doc():Document = Jsoup.parse("""<main class="dash"><header class="my-courses__head"><div>
        <h1 class="my-courses__title">কুইজ</h1><p class="my-courses__subtitle">$summary</p></div></header>
        <section class="mq"><header class="mq-head"><div class="mq-head__top">
        <h2 class="mq-head__title">Fixture course</h2><a class="btn btn--outline mq-head__lb" href="/dashboard/leaderboard?course=$slug">লিডারবোর্ড</a></div>
        <div class="mq-progress"><div class="mq-progress__bar"><span></span></div><p class="mq-progress__text">$progress <b>০%</b></p></div>
        <dl class="mq-stats"><div><dt>কুইজ দেওয়া</dt><dd>০</dd></div><div><dt>গড় স্কোর</dt><dd>—</dd></div>
        <div><dt>এই মাসে অবস্থান</dt><dd>—</dd></div><div><dt>সর্বকালে অবস্থান</dt><dd>—</dd></div></dl></header>
        <a class="mq-next" href="$second"><span class="mq-next__icon"></span><span class="mq-next__text"><small>পরবর্তী কুইজ · ২.২</small>
        <b>Fixture next</b></span><span class="mq-next__cta">শুরু করুন →</span></a>
        <ul class="mq-list">${row("২.১",first,"Fixture one")}${row("২.২",second,"Fixture next")}</ul></section></main>""")
}

