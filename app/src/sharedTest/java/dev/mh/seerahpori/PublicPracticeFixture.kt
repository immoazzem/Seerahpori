package dev.mh.seerahpori

import org.jsoup.Jsoup

/** Invented labels. Public choice buttons only; never starts an attempt. */
internal object PublicPracticeFixture {
    val levels=listOf("Mixed", "Easy", "Medium", "Advanced")
    val lengths=listOf("10", "20", "50")
    fun html(level:Int=0, length:Int=0):String {
        fun group(titles:List<String>,selected:Int,size:Boolean):String = titles.mapIndexed { i,title ->
            val on=i==selected
            """<button type="button" aria-pressed="$on" class="cq-tile${if(size)" cq-tile--size" else ""}${if(on)" is-on" else ""}"><strong>$title</strong><span>${if(size)"questions" else "difficulty"}</span></button>"""
        }.joinToString("")
        return """<main class="cq"><h1 class="cq-hero__title">Fixture practice</h1><p class="cq-hero__lead">Fixture introduction</p>
          <form class="cq-setup" method="post"><input type="hidden" name="fixture" value="ignored-private">
          <section><div class="cq-tiles cq-tiles--4">${group(levels,level,false)}</div></section>
          <section><div class="cq-tiles cq-tiles--3">${group(lengths,length,true)}</div></section>
          <section><label>Account field<input name="example" value="ignored-person"></label><p class="cq-note">An account may be created or linked.</p></section>
          <button type="submit">Start attempt</button></form></main>"""
    }
    fun withFacts()=doc().apply {
        head().append("<link rel='canonical' href='/quiz'>")
        selectFirst("main.cq")!!.prepend("<section class='cq-hero'><div class='cq-hero__inner'>"+
            "<ul class='cq-hero__facts'><li>Fixture question pool</li><li>Fixture difficulty range</li>"+
            "<li>Fixture repeat policy</li></ul></div></section>")
    }
    fun doc(level:Int=0,length:Int=0)=Jsoup.parse(html(level,length),Site.QUIZ)
}
