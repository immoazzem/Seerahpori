package dev.mh.seerahpori

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

/** Display data from the publisher's public catalog dialog; not a book, price quote or access grant. */
internal data class CampaignBook(
    val id:String,val title:String,val coverKey:String,val subtitle:String,val author:String,
    val language:String,val publisher:String,val pages:Int?,val description:String,
    val highlights:List<String>,val contents:List<String>,val authorBio:String,
    val translator:String,val editor:String,
) {
    val identity:String get()=listOf(id,title,coverKey).joinToString("\n")
}

/** Resolve against this response only, never against an old pane or a title-only match. */
internal fun CampaignInfo.confirmedBook(identity:String):CampaignBook? =
    bookDetails.values.singleOrNull { it.identity==identity }

internal object CampaignBooks {
    private val uuid=Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
    // A comparison key, never a fetch destination. Never read a PDF, cover or any other asset here.
    private val coverPattern=Regex("/media/courses/[0-9]{4}/(?:0[1-9]|1[0-2])/"+uuid.pattern+"\\.(?:jpg|jpeg|png|webp)")
    private val record=Regex("[0-9a-f]{1,8}")
    private val component=Regex(Regex.escape("\$L")+"[0-9a-f]{1,8}")
    private val known=setOf("id","title","subtitle","author","coverUrl","translator","editor","publisher",
        "description","authorBio","highlights","contents","language","pageCount","ebookPriceBdt")
    private data class Card(val title:String,val cover:String,val amount:Long)
    private fun JSONArray.members()=(0 until length()).map { opt(it) }
    private fun Element.only(css:String)=children().singleOrNull { it.`is`(css) }
    private fun JSONObject.num(key:String,max:Long):Long? {
        val raw=opt(key)
        if(raw==null || raw==JSONObject.NULL) return null
        require(raw is Int || raw is Long)
        return (raw as Number).toLong().also {require(it in 0..max)}
    }
    private fun plain(raw:Any?,limit:Int):String {
        if(raw==null || raw==JSONObject.NULL) return ""
        require(raw is String && raw.length<=limit)
        val text=raw.trim()
        require(!text.startsWith('$') && text.none { it=='<' || it=='>' || it.isISOControl() && it !in "\n\r\t" })
        return text
    }
    private fun JSONObject.lines(key:String):List<String> {
        val arr=opt(key)
        if(arr==null || arr==JSONObject.NULL) return emptyList()
        require(arr is JSONArray && arr.length()<=256)
        return arr.members().map { plain(it,500).also { line->require(line.isNotBlank()) } }
    }
    private fun amount(text:String):Long? {
        val t=text.replace(" ","")
        if(!t.matches(Regex("৳[0-9০-৯]{1,8}(?:,[0-9০-৯]{2,3})*"))) return null
        return t.drop(1).filterNot {it==','}.map { it.digitToInt() }.joinToString("").toLongOrNull()
    }
    private fun Element.unsafe():Boolean = attributes().any {
        val k=it.key.lowercase()
        k.startsWith("on") || k in setOf("href","form","formaction","formmethod","formtarget","action","download","target","data-href","data-url","popovertarget","commandfor")
    }
    private fun card(row:Element):Card? {
        val b=row.only("button.lp-ebook__btn[type=button][aria-haspopup=dialog]") ?: return null
        if(row.childrenSize()!=1 || !PublicCourseDetails.activeControl(b) ||
            (sequenceOf(b)+b.parents().asSequence()).any { it.unsafe() || it.normalName() in setOf("a","form") } ||
            b.getAllElements().any { node -> node!==b && (node.unsafe() ||
                node.normalName() in setOf("a","button","form","input","textarea","select","iframe","script","template")) }) return null
        val title=b.only("span.lp-ebook__title")?.takeIf { it.childrenSize()==0 && PublicCourseDetails.activeControl(it) }?.text()?.trim().orEmpty()
        if(title.isBlank() || b.attr("aria-label")!="বিস্তারিত: "+title) return null
        val img=b.only("span.lp-ebook__cover")?.only("img[src]") ?: return null
        val cover=img.attr("src")
        if(!coverPattern.matches(cover) || img.hasAttr("srcset") || img.unsafe()) return null
        val was=b.only("span.lp-ebook__price")?.only("del")?.takeIf { PublicCourseDetails.activeControl(it) } ?: return null
        return Card(title,cover,amount(was.text()) ?: return null)
    }
    private fun array(text:String):JSONArray {
        val parser=JSONTokener(text)
        val a=parser.nextValue()
        require(a is JSONArray && parser.nextClean()=='\u0000')
        return a
    }
    private fun element(node:Any?,type:String):JSONObject? {
        val a=node as? JSONArray ?: return null
        if(a.length()!=4 || a.opt(0)!="$" || a.opt(1)!=type || !a.isNull(2)) return null
        return a.optJSONObject(3)
    }
    private fun JSONObject.css(token:String)=optString("className").split(' ').contains(token)

    /** Read only the one book component in the public book-section record. No JS evaluation,
     * global recursive key search, reference dereferencing, API guessing or secondary requests. */
    private fun props(doc:Document,heading:String):List<JSONObject>? {
        val stream=StringBuilder()
        for(s in doc.select("body > script:not([src])")) {
            val code=s.data().trim()
            if(!code.startsWith("self.__next_f.push([1,")) continue
            if(!code.endsWith(")")) return null
            val frame=array(code.substringAfter("push(").dropLast(1))
            if(frame.length()!=2 || frame.opt(0)!=1) return null
            val chunk=frame.opt(1) as? String ?: return null
            if(stream.length+chunk.length>2*1024*1024) return null
            stream.append(chunk)
        }
        val groups=mutableListOf<List<JSONObject>>()
        for(line in stream.lineSequence()) {
            if(!line.contains("lp-books") || !line.contains("\"books\"")) continue
            if(!record.matches(line.substringBefore(':'))) return null
            val outer=element(array(line.substringAfter(':')),"section") ?: return null
            if(!outer.css("lp-section") || outer.opt("aria-label")!=heading) return null
            val inner=element(outer.opt("children"),"div") ?: return null
            if(!inner.css("lp-books")) return null
            val parts=inner.optJSONArray("children") ?: return null
            val panels=parts.members().filterIsInstance<JSONArray>().filter { it.optJSONObject(3)?.has("books")==true }
            val panel=panels.singleOrNull() ?: return null
            val type=panel.opt(1) as? String ?: return null
            if(!component.matches(type)) return null
            val p=element(panel,type) ?: return null
            if(p.opt("heading")!=heading) return null
            val b=p.optJSONArray("books") ?: return null
            if(b.length() !in 1..180) return null
            groups+=b.members().map { it as? JSONObject ?: return null }
        }
        return groups.singleOrNull()
    }
    private fun metadata(item:JSONObject,card:Card):CampaignBook? {
        if(item.keys().asSequence().any { it !in known }) return null
        val id=plain(item.opt("id"),36)
        if(!uuid.matches(id) || item.opt("coverUrl")!=card.cover || item.num("ebookPriceBdt",10_000_000)!=card.amount) return null
        fun field(key:String,n:Int=240)=plain(item.opt(key),n)
        val desc=field("description",6000);val high=item.lines("highlights");val contents=item.lines("contents")
        val author=field("author");val bio=field("authorBio",6000)
        if(desc.isBlank() && high.isEmpty() && contents.isEmpty() && author.isBlank() && bio.isBlank()) return null
        return CampaignBook(id,card.title,card.cover,field("subtitle",500),author,field("language"),
            field("publisher"),item.num("pageCount",100_000)?.also {require(it>0)}?.toInt(),desc,high,contents,bio,
            field("translator"),field("editor"))
    }
    fun read(doc:Document):Map<String,CampaignBook> {
        if(doc.location()!=PublicCampaign.URL || doc.select("head base[href]").isNotEmpty()) return emptyMap()
        val section=doc.select("main > section.lp-section[aria-label] > div.lp-books > section.lp-ebooks[aria-labelledby=books-heading]").singleOrNull() ?: return emptyMap()
        val heading=section.only("h2.course-block__title#books-heading")?.text()?.trim().orEmpty()
        val dialog=section.only("dialog.ebook-dialog[aria-labelledby=ebook-dialog-title]") ?: return emptyMap()
        if(heading.isEmpty() || section.parent()?.parent()?.attr("aria-label")!=heading ||
            dialog.childrenSize()!=0 || dialog.text().isNotEmpty() || dialog.unsafe()) return emptyMap()
        val rows=section.only("ul.lp-ebooks__grid")?.children()?.filter { it.`is`("li.lp-ebook:not(.lp-ebook--more)") }.orEmpty()
        if(rows.size !in 1..180) return emptyMap()
        val records=try { props(doc,heading) } catch(_:Exception) { null } ?: return emptyMap()
        val titles=rows.flatMap { it.select(".lp-ebook__title").map(Element::text) }.groupingBy { it }.eachCount()
        val covers=rows.flatMap { it.select(".lp-ebook__cover > img[src]").map { img->img.attr("src") } }.groupingBy { it }.eachCount()
        val byName=records.groupBy { it.opt("title") }
        val byId=records.groupingBy { it.opt("id") }.eachCount()
        val byCover=records.groupingBy { it.opt("coverUrl") }.eachCount()
        return rows.mapNotNull { row ->
            val c=card(row) ?: return@mapNotNull null
            val item=byName[c.title]?.singleOrNull() ?: return@mapNotNull null
            if(titles[c.title]!=1 || covers[c.cover]!=1 || byId[item.opt("id")]!=1 || byCover[c.cover]!=1) return@mapNotNull null
            val book=try { metadata(item,c) } catch(_:Exception) { null } ?: return@mapNotNull null
            c.title to book
        }.toMap()
    }
}
