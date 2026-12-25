package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/** Invented accounts; no saved provider HTML, user IDs or credential values. */
internal object ProfileSettingsFixture {
    const val lockLabel="এটি দিয়ে লগইন করেছেন"
    const val lockHint="যে নম্বর বা ইমেইল দিয়ে লগইন করেছেন, সেটি এখান থেকে বদলানো যায় না।"
    fun row(label:String,value:String,locked:Boolean):String = """<div class="profile-row${if(locked) " is-locked" else ""}">
        <span class=profile-row__icon></span><div class=profile-row__main>
        <span class=profile-row__label>$label${if(locked) "<span class=profile-row__tag>$lockLabel</span>" else ""}</span>
        <span class=profile-row__value><bdi>$value</bdi></span>
        ${if(locked) "<p class=profile-row__hint>$lockHint</p>" else ""}</div>
        ${if(locked) "" else "<button class=profile-row__edit type=button>সম্পাদনা</button>"}</div>"""
    fun doc(name:String="Fixture learner A",email:String="a@example.invalid",emailLocked:Boolean=false):Document = Jsoup.parse("""
        <main class=dash><section class=profile-hero><h1 class=profile-hero__name>$name</h1>
        <p class=profile-hero__joined>Fixture joined date</p></section><section class=profile-panel>
        <h2 class=profile-panel__title>অ্যাকাউন্টের তথ্য</h2><div class=profile-rows>
        ${row("নাম",name,false)}${row("মোবাইল নম্বর","Fixture number",!emailLocked)}${row("ইমেইল",email,emailLocked)}
        </div><div class=profile-google><span class=profile-google__state>Fixture connection state</span></div>
        </section></main>""",StudyRoutes.PROFILE)
}
