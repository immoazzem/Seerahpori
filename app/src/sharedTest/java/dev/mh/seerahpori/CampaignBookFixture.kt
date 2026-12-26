package dev.mh.seerahpori

import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.time.Instant

/** Invented public editorial metadata only. Never commit a downloaded page or a real book. */
internal object CampaignBookFixture {
    const val title="Written letters"
    const val heading="Books with this course"
    const val id="00000000-0000-4000-8000-000000000001"
    const val cover="/media/courses/2026/12/00000000-0000-4000-8000-000000000002.jpg"
    fun obj()=JSONObject().put("id",id).put("title",title).put("coverUrl",cover)
        .put("author","A public author").put("subtitle","A short guide").put("language","Bangla")
        .put("publisher","Public publisher").put("pageCount",73).put("ebookPriceBdt",200)
        .put("description","Public description").put("highlights",JSONArray().put("Published highlight"))
        .put("contents",JSONArray().put("Published heading")).put("authorBio","A public biography")
    fun card(name:String=title,path:String=cover)="""<li class="lp-ebook"><button type="button" class="lp-ebook__btn" aria-haspopup="dialog" aria-label="বিস্তারিত: $name"><span class="lp-ebook__cover"><img src="$path"></span><span class="lp-ebook__title">$name</span><span class="lp-ebook__price"><del>৳২০০</del></span></button></li>"""
    private fun elem(type:String,props:JSONObject)=JSONArray().put("$").put(type).put(JSONObject.NULL).put(props)
    fun frame(books:JSONArray=JSONArray().put(obj()),componentHeading:String=heading,wrapper:String="container lp-narrow lp-books"):String {
        val modal=elem("\$L42",JSONObject().put("books",books).put("heading",componentHeading))
        val ribbon=elem("p",JSONObject().put("className","lp-ribbon").put("children","E-books with course"))
        val inside=elem("div",JSONObject().put("className",wrapper).put("children",JSONArray().put(ribbon).put(modal)))
        return "1d:"+elem("section",JSONObject().put("className","lp-section").put("aria-label",heading).put("children",inside)).toString()+"\n"
    }
    fun script(s:String)="<script>self.__next_f.push("+JSONArray().put(1).put(s)+")</script>"
    fun doc(rows:String=card(),scripts:String=script(frame())):Document = Jsoup.parse("""<head><link rel="canonical" href="/lp/quran-shikhi"></head>
        <body><main><section class="lp-hero"><h1 class="lp-hero__title">Course campaign</h1><p class="lp-hero__highlight">About course</p></section>
        <section class="lp-section" aria-label="$heading"><div class="container lp-narrow lp-books"><section class="course-block course-books lp-ebooks" aria-labelledby="books-heading"><h2 class="course-block__title" id="books-heading">$heading</h2><ul class="lp-ebooks__grid">$rows</ul>
        <dialog class="ebook-dialog" aria-labelledby="ebook-dialog-title"></dialog></section></div></section></main>$scripts</body>""",PublicCampaign.URL)
    fun info(doc:Document=doc())=PublicCampaign.parse(doc,Instant.now())
}

