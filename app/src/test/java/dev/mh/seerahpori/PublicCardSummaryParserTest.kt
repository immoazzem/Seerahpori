package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicCardSummaryParserTest {
    internal fun parsed(body:String): PublicCourse {
        val html="""<main><section class="courses"><article class="course-card"><div class="course-card__body">
            <h2 class="course-card__title"><a href="/courses/sample">A course</a></h2>
            $body<span class="course-card__final">৳৫০০</span>
            </div></article></section></main>"""
        return PublicCourses.list(Jsoup.parse(html,Site.CATALOG)).single()
    }
    @Test fun onlyChangingOrWithdrawingThePublisherDescriptionChangesTheSameCard() {
        val first=parsed("""<p class="course-card__desc">First published description.</p>""")
        val revised=parsed("""<p class="course-card__desc">Revised published description.</p>""")
        val withdrawn=parsed("")
        assertEquals(first.url,revised.url)
        assertEquals(first.price,withdrawn.price)
        assertNotEquals("Catalog discarded the publisher's revision",first,revised)
        assertNotEquals("Withdrawal must remove the previous description",revised,withdrawn)
    }

    @Test fun readsOnePlainVisibleParagraphWithoutRepeatingMetadataOrMixingCards() {
        fun desc(value:String)="<p class='course-card__desc'>$value</p>"
        val source="একসাথে 👩🏽‍🏫 শিখি।"
        val formatted="একসাথে <strong>👩🏽‍🏫</strong> <span hidden>Not public</span>শিখি।"
        assertEquals(source,parsed(desc(formatted)+desc(source)).summary)
        assertEquals("",parsed(desc("First")+desc("Different")).summary)
        assertEquals("",parsed(desc("A course")).summary)
        assertEquals("",parsed(desc("৳৫০০")).summary)
        assertEquals("",parsed("<aside>"+desc("Neighbor")+"</aside>").summary)
        assertEquals("",parsed("<p hidden class='course-card__desc'>Private placeholder</p>").summary)
        assertEquals("",parsed(desc("<a href='/checkout'>Enroll here</a>")).summary)
        assertEquals("",parsed("<h2 class='course-card__title'><a href='/courses/other'>Other</a></h2>"+desc("Ambiguous identity")).summary)
    }

    @Test fun sizeBoundsUseWholePublisherWordsNeverHalfABengaliClusterOrEmoji() {
        fun desc(s:String)=parsed("<p class='course-card__desc'>$s</p>").summary
        val word="👩🏽‍🏫ক্ষেত্র"
        val prefix="a".repeat(116)
        val text="$prefix $word শেষে বলি"
        assertEquals(prefix+"…",PublicCardSummaries.compact(text))
        val longPrefix="x".repeat(4092)
        assertEquals(longPrefix+"…",desc("$longPrefix $word বাক্যটি"))
        assertEquals("",desc("x".repeat(4200)))
        assertEquals("",PublicCardSummaries.compact("x".repeat(130))) // no unsafe cut; native disclosure still opens the whole word
        assertEquals("সহজ পাঠ",PublicCardSummaries.compact("সহজ পাঠ"))
    }

    @Test fun explicitHiddenStylesAndHiddenCardAncestorsNeverBecomeReaderCopy() {
        fun desc(s:String)=parsed("<p class='course-card__desc'>$s</p>").summary
        assertEquals("Published text",desc("Published <b style='color:red; DISPLAY : none !important'>hidden draft</b>text"))
        assertEquals("",parsed("<p class='course-card__desc' style='visibility: hidden;'>Hidden paragraph</p>").summary)
        assertEquals("Visible",desc("<span style='display:inline'>Visible</span>"))
        val listing="""<main><section class="courses"><div hidden><article class="course-card"><div class="course-card__body">
            <h2 class="course-card__title"><a href="/courses/sample">A course</a></h2>
            <p class="course-card__desc">Not presented</p></div></article></div></section></main>"""
        assertEquals("",PublicCourses.list(Jsoup.parse(listing,Site.CATALOG)).single().summary)
    }

    @Test fun duplicateUrlArticlesCannotEnterTheNativeIndexEvenIfOneHasNoDescription() {
        fun card(description:String)="""<article class="course-card"><div class="course-card__body">
            <h2 class="course-card__title"><a href="/courses/sample">A course</a></h2>
            $description</div></article>"""
        val menu="""<nav class="course-filters"><a class="course-filter is-active" aria-current="page" href="/courses">
          All<span class="course-filter__count">1</span></a></nav>"""
        val first=card("<p class='course-card__desc'>First copy</p>")
        for(other in listOf("", "<p class='course-card__desc'>Conflicting copy</p>")) {
            val doc=Jsoup.parse("<main><section class='courses'>"+menu+first+card(other)+"</section></main>",Site.CATALOG)
            val failure=assertThrows(IllegalStateException::class.java) { PublicCourseCategories.parse(Site.CATALOG,doc) }
            assertEquals("A listed course could not be read",failure.message)
        }
    }
}
