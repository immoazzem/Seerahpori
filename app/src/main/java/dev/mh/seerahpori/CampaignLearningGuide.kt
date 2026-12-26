package dev.mh.seerahpori

import org.jsoup.nodes.Element

internal data class GuideRow(val text:String,val label:String="",val instructor:CampaignInstructorKey?=null)
internal data class GuideSection(val title:String,val rows:List<GuideRow>)
internal data class CampaignQuestion(val question:String,val answer:String,val initiallyOpen:Boolean)
internal data class CampaignGuide(val sections:List<GuideSection> = emptyList(),val faqHeading:String="",val questions:List<CampaignQuestion> = emptyList()) {
    val empty get()=sections.isEmpty() && questions.isEmpty()
}

/** Read the named, anonymous learning sections only. No script, alternate structured data,
 * links, ebook, action or account state is used as a fallback; an instructor control carries only its visible identity. */
internal object CampaignLearningGuide {
    private val concealed=setOf("hidden","visually-hidden","sr-only","screen-reader-only","d-none","invisible")
    private fun Element.actionAttrs()=attributes().any {
        it.key.startsWith("on",true) || it.key.lowercase() in setOf("href","formaction","popover","popovertarget")
    }
    private fun Element.customControl()=hasAttr("role") || hasAttr("tabindex") || hasAttr("contenteditable") ||
        hasAttr("aria-controls") || hasAttr("aria-pressed") || hasAttr("disabled") || attr("aria-disabled").equals("true",true)
    private fun Element.visible()=PublicCourseDetails.activeControl(this) &&
        (sequenceOf(this)+parents().asSequence()).none { n->
            n.actionAttrs() || n.customControl() || n.tagName() in setOf("dialog","a","button","script","style","iframe") ||
                n.classNames().any { it.lowercase() in concealed } || n.attr("style").isNotBlank()
        }

    private fun Element.one(selector:String)=children().singleOrNull { it.`is`(selector) }?.takeIf { it.visible() }
    private fun Element.named(id:String):Element? {
        val s=one("section.lp-section[aria-labelledby="+id+"]") ?: return null
        if(select("[id="+id+"]").size!=1) return null
        return s.one("div.container.lp-narrow")
    }

    /** Preserve simple visible emphasis, strip decorative or explicitly hidden descendants.
     * Complex or interactive content cannot silently change meaning by dropping its link/control. */
    private fun plain(n:Element?,max:Int=1500):String {
        if(n==null || !n.visible()) return ""
        val copy=n.clone()
        val stripped=java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Element,Boolean>())
        for(child in copy.getAllElements().drop(1)) {
            if(child.parent() in stripped) { stripped.add(child); continue }
            if(child.tagName()=="svg" || child.hasAttr("hidden") || child.hasAttr("inert") ||
                child.attr("aria-hidden").equals("true",true) || child.classNames().any { it.lowercase() in concealed }) {
                stripped.add(child);child.remove()
            }
            else if(child.tagName() !in setOf("b","strong","em","i","span","br","small") ||
                child.actionAttrs() || child.customControl() || child.attr("style").isNotBlank() || child.hasAttr("class")) return ""
        }
        return copy.text().trim().takeIf { it.length in 1..max }.orEmpty()
    }

    private fun Element.list(selector:String,row:String):List<Element> {
        val box=one(selector) ?: return emptyList()
        val items=box.children()
        if(items.size !in 1..80) return emptyList()
        return items.filter { it.`is`(row) && it.visible() }
    }

    private data class Teacher(val body:Element,val name:String,val role:String,val teasers:List<String>,val lastTeaser:Element?) {
        val key get()=CampaignInstructorKey(name,role,teasers)
        fun panel():Element? = lastTeaser?.let { anchor->CampaignInstructorPanel.resolve(body)?.takeIf {
            it.parent()?.previousElementSibling()===anchor
        } }
    }

    private fun teachers(box:Element):List<Teacher> = box.list("ul.lp-teachers","li.lp-teacher").mapNotNull { card->
        val body=card.one("div.lp-teacher__body") ?: return@mapNotNull null
        val name=plain(body.one("h3.lp-teacher__name"),240)
        if(name.isBlank()) return@mapNotNull null
        val role=plain(body.one("p.lp-teacher__role"),300)
        val bios=body.children().filter { it.`is`("p.lp-teacher__bio") && it.visible() }
        val values=bios.takeIf { it.size<=8 }.orEmpty().map { plain(it,4000) }
        val anchor=bios.lastOrNull()?.takeIf { values.isNotEmpty() && values.none(String::isBlank) }
        Teacher(body,name,role,values.filter(String::isNotBlank),anchor)
    }

    fun instructor(main:Element,key:CampaignInstructorKey):List<String>? {
        val box=main.named("lp-instructor") ?: return null
        if(plain(box.one("h2#lp-instructor.lp-title"),200).isBlank()) return null
        val teacher=teachers(box).singleOrNull {it.name==key.name} ?: return null
        if(key.role.isBlank() || key.teasers.isEmpty() || teacher.key!=key) return null
        return teacher.panel()?.let(CampaignInstructorPanel::paragraphs)
    }

    fun read(main:Element):CampaignGuide {
        val sections=mutableListOf<GuideSection>()
        fun group(heading:String,rows:List<GuideRow>) { if(heading.isNotBlank() && rows.isNotEmpty()) sections.add(GuideSection(heading,rows)) }
        main.named("lp-intro")?.let { box->
            val intro=box.one("div.lp-intro")
            val head=plain(intro?.one("h2#lp-intro.lp-title"),200)
            if(head.isNotBlank() && intro!=null) {
                val lead=plain(intro.one("p.lp-intro__lead"))
                val points=intro.list("ul.lp-intro__points","li").map { plain(it.one("p")) }
                group(head,(listOf(lead)+points).filter { it.isNotBlank() }.map(::GuideRow))
                val sub=box.one("h2.lp-title.lp-title--center")
                if(sub!=null && sub.nextElementSibling()===box.one("ul.lp-features")) {
                    group(plain(sub,200),box.list("ul.lp-features","li.lp-feature").mapNotNull { card->
                        val label=plain(card.one("span.lp-feature__title"),240);val body=plain(card.one("span.lp-feature__text"))
                        if(label.isBlank() || body.isBlank()) null else GuideRow(body,label)
                    })
                }
            }
        }
        fun points(id:String,selector:String) {
            main.named(id)?.let { box->
                val head=plain(box.one("h2.lp-title#"+id),200)
                group(head,box.list(selector,"li").map(::plain).filter(String::isNotBlank).map(::GuideRow))
            }
        }
        points("lp-learn","ul.lp-checks:not(.lp-checks--cards)")
        main.named("lp-instructor")?.let { box->
            val people=teachers(box)
            val uses=people.groupingBy { it.name }.eachCount()
            val names=people.flatMap { teacher->
                val verified=teacher.role.isNotBlank() && teacher.teasers.isNotEmpty() && uses[teacher.name]==1 &&
                    teacher.panel()!=null
                listOf(GuideRow(teacher.role,teacher.name))+teacher.teasers.mapIndexed { index,text->
                    GuideRow(text,instructor=teacher.key.takeIf { verified && index==teacher.teasers.lastIndex })
                }
            }
            group(plain(box.one("h2#lp-instructor.lp-title"),200),names)
        }
        points("lp-audience","ul.lp-checks.lp-checks--cards")
        val faq=main.named("lp-faq") ?: return CampaignGuide(sections)
        val head=plain(faq.one("h2#lp-faq.lp-title"),200)
        if(head.isBlank()) return CampaignGuide(sections)
        val pairs=faq.list("div.faq","details.faq__item").mapNotNull { row->
            // Grouped or custom scripted disclosures don't have the independently togglable
            // semantics observed on this campaign. Don't substitute one behavior for the other.
            if(row.hasAttr("name") || row.hasAttr("role")) return@mapNotNull null
            val summary=row.one("summary.faq__question") ?: return@mapNotNull null
            if(row.children().firstOrNull()!==summary || summary.hasAttr("role") ||
                summary.getAllElements().any { it.actionAttrs() }) return@mapNotNull null
            val label=summary.one("span:not(.faq__icon)") ?: return@mapNotNull null
            if(summary.ownText().isNotBlank() || summary.children().any { it!==label &&
                !(it.`is`("span.faq__icon") && it.attr("aria-hidden").equals("true",true)) }) return@mapNotNull null
            val q=plain(label,360); val a=plain(row.one("p.faq__answer"),4000)
            if(q.isEmpty() || a.isEmpty()) null else CampaignQuestion(q,a,row.hasAttr("open"))
        }
        val counts=pairs.groupingBy { it.question }.eachCount()
        return CampaignGuide(sections,head,pairs.filter { counts[it.question]==1 })
    }
}
