package dev.mh.seerahpori

import org.jsoup.nodes.Element

/** The course and its Continue destination still exist when the site cannot establish
 * how many lessons were completed. Never repair a broken count into a plausible one. */
internal object EnrollmentProgressEvidence {
    private val textFields=setOf("span","strong","b","small","p","em")
    private val spaces=Regex("""[\s\u00a0\u202f]+""")
    private val percent=Regex("""[0-9]{1,3}\s*%""")
    private val count=Regex(
        """([0-9]{1,10})\s*/\s*([0-9]{1,10})\s+(?:ক্লাস সম্পন্ন|lessons? completed)(?:\s*([0-9]{1,3})\s*%)?""",
        RegexOption.IGNORE_CASE
    )
    private fun clean(raw:String)=raw.western().replace(spaces," ").trim()

    fun read(card:Element):Pair<Int,Int>? {
        val row=card.select(".my-course__progress-row").filter {
            it.closest(".my-course")===card && visibleEnrollmentEvidence(it)
        }.singleOrNull() ?: return null
        // A single visible count label, optionally followed by its separate percentage.
        // Text from different cells may not be combined to manufacture a missing count.
        val fields=row.children()
        val label=if(fields.isEmpty()) row.ownText() else {
            if(row.ownText().isNotBlank() || fields.size !in 1..2 || fields.any {
                it.normalName() !in textFields || it.childrenSize()!=0 || !visibleEnrollmentEvidence(it)
            }) return null
            if(fields.size==2 && !percent.matches(clean(fields[1].ownText()))) return null
            fields.joinToString(" ") { it.ownText() }
        }
        if(label.length>160) return null
        val match=count.matchEntire(clean(label)) ?: return null
        val done=match.groupValues[1].toIntOrNull() ?: return null
        val total=match.groupValues[2].toIntOrNull() ?: return null
        if(total==0 || done>total) return null
        match.groups[3]?.value?.toInt()?.let { displayed ->
            // A whole percentage may be rounded; a contradictory one is not progress evidence.
            val numerator=100L*done
            if(displayed.toLong() !in (numerator/total)..((numerator+total-1L)/total)) return null
        }
        return done to total
    }
}
