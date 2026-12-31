package dev.mh.seerahpori;

import static org.junit.Assert.*;
import java.util.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.Test;

public class GiftDeliveryNotesTest {
    static final String URL = "https://www.seerahpori.com/gift";
    static String row(String title,String body) {
        return "<li><span aria-hidden='true' class='gift-perks__icon'><svg></svg></span><span><strong>"
            +title+"</strong><small>"+body+"</small></span></li>";
    }
    static Document shelf(String rows) {
        return Jsoup.parse("<main><div class='gift-wrap'><ul class='gift-grid'><li>Offer</li></ul>"+
            "<ul class='gift-perks'>"+rows+"</ul></div></main>",URL);
    }
    @Test public void keepsPublisherOrderAndPairsInsteadOfMakingACoursePromise() {
        Document d=shelf(row("Notification","First")+row("Greeting","Second"));
        var notes=GiftDeliveryNotes.read(d,URL);
        assertEquals(List.of("Notification","Greeting"),new ArrayList<>(notes.keySet()));
        assertEquals(List.of("First","Second"),new ArrayList<>(notes.values()));
        assertThrows(UnsupportedOperationException.class,()->notes.put("Bad","Change"));
    }
    @Test public void scopeIsExactAndNeverBorrowsFromACardOrFooter() {
        Document d=shelf(row("Title","Body"));
        var section=d.selectFirst(".gift-perks"); section.remove();
        d.selectFirst(".gift-grid li").appendChild(section);
        d.body().append("<footer><ul class='gift-perks'>"+row("Footer","Unrelated")+"</ul></footer>");
        assertTrue(GiftDeliveryNotes.read(d,URL).isEmpty());
        d=shelf(row("Title","Body")); assertTrue(GiftDeliveryNotes.read(d,URL+"/other").isEmpty());
        d.head().append("<link rel='canonical' href='/other'>");
        assertTrue(GiftDeliveryNotes.read(d,URL).isEmpty());
    }
    @Test public void incompleteHiddenInteractiveOrDuplicatedCopyNeverYieldsAPartialSection() {
        for(String bad:List.of(row("A","Other"),row("B",""),row("B","<a href='/buy'>Action</a>"),
                row("B","Other").replace("<li>","<li hidden>"),row("B","Other").replace("<small>","<small style='display:none'>"),
                row("B","Other").replace("aria-hidden='true'","aria-hidden='false'"),
                row("B","Other").replace("<span><strong>","<span>prefix<strong>"))) {
            assertTrue(bad,GiftDeliveryNotes.read(shelf(row("A","One")+bad),URL).isEmpty());
        }
    }
    @Test public void refreshReplacesWholeSectionAndWithdrawnNotesStayAbsent() {
        Document d=shelf(row("Published","Original"));
        assertEquals("Original",GiftDeliveryNotes.read(d,URL).get("Published"));
        d.selectFirst("small").text("Revised"); assertEquals("Revised",GiftDeliveryNotes.read(d,URL).get("Published"));
        d.selectFirst(".gift-perks").remove(); assertTrue(GiftDeliveryNotes.read(d,URL).isEmpty());
        assertEquals("Offer",d.selectFirst(".gift-grid li").text());
    }
}
