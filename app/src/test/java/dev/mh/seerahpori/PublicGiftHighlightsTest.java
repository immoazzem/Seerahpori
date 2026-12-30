package dev.mh.seerahpori;

import java.util.List;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.Test;
import static org.junit.Assert.*;

/** Synthetic, public shelf markup. No checkout, account session or publisher copy. */
public class PublicGiftHighlightsTest {
    private static final String PAGE = "https://www.seerahpori.com/gift";
    private static final String MARK = "<svg class='lucide-check' aria-hidden='true'><path d='M1 2'></path></svg>";

    private static String card(String rows) {
        return "<li><article class='gift-offer'><div class='gift-offer__body'><ul class='gift-points'>"
            + rows + "</ul></div></article></li>";
    }
    private static Document shelf(String list) {
        return Jsoup.parse("<main><div class='gift-wrap'><ul class='gift-grid'>" + list
            + "</ul></div></main>", PAGE);
    }
    private static List<String> read(Document doc, int index) {
        return PublicGiftHighlights.read(doc, doc.select("article.gift-offer").get(index), PAGE);
    }
    @Test public void readsOnlyTheSelectedCardsCompletePublishedListInOrder() {
        Document d = shelf(card("<li>"+MARK+"Letters</li><li>Words</li>")+
            card("<li>Timeline</li><li>Sources</li><li>Context</li>"));
        assertEquals(List.of("Letters","Words"),read(d,0));
        assertEquals(List.of("Timeline","Sources","Context"),read(d,1));
        assertThrows(UnsupportedOperationException.class, () -> read(d,0).add("Not published"));
    }
    @Test public void removingOneListNeverBorrowsASiblingOrFooter() {
        Document d = shelf(card("<li>A</li>")+card("<li>B</li>"));
        d.selectFirst(".gift-points").remove();
        d.selectFirst("main").append("<ul class='gift-points'><li>Footer sample</li></ul>");
        assertEquals(List.of(),read(d,0));
        assertEquals(List.of("B"),read(d,1));
    }
    @Test public void refusesAnotherDocumentAndConflictingOrDuplicateCanonicalDeclarations() {
        Document d = shelf(card("<li>A</li>"));
        Element first = d.selectFirst("article");
        assertEquals(List.of(),PublicGiftHighlights.read(shelf(card("<li>B</li>")),first,PAGE));
        assertEquals(List.of(),PublicGiftHighlights.read(d,first,PAGE+"?view=all"));
        d.head().append("<link rel='canonical' href='"+PAGE+"'>");
        assertEquals(List.of("A"),read(d,0));
        d.head().selectFirst("link").attr("href",PAGE+"?view=other");
        assertEquals(List.of(),read(d,0));
        d.head().selectFirst("link").attr("href",PAGE);
        d.head().append("<link rel='alternate CANONICAL' href='"+PAGE+"'>");
        assertEquals(List.of(),read(d,0));
    }
    @Test public void unknownHiddenOrInteractiveRowsDoNotLeakEvenAPartialList() {
        for (String row : List.of("<li hidden>secret</li>", "<li style='visibility: hidden !important'>x</li>",
            "<li><a href='/elsewhere'>Link</a></li>", "<li><svg aria-hidden='false'><title>private</title></svg>Y</li>",
            "<li><svg aria-hidden='true' class='lucide-check'><text>not decoration</text></svg>X</li>",
            "<li>A</li>","<li></li>","<li> "+"x".repeat(401)+"</li>","<div>B</div>")) {
            assertEquals(row,List.of(),read(shelf(card("<li>A</li>"+row)),0));
        }
    }
    @Test public void hiddenAndNestedCopiesAreNotCardOwnedLists() {
        Document d = shelf(card("<li>A</li>"));
        d.selectFirst(".gift-wrap").attr("aria-hidden","true");
        assertTrue(read(d,0).isEmpty());
        d.selectFirst(".gift-wrap").removeAttr("aria-hidden");
        d.selectFirst(".gift-points").wrap("<div class='widget'></div>");
        assertTrue(read(d,0).isEmpty());
        d = shelf(card("<li>B</li>"));
        d.selectFirst(".gift-offer__body").append("<ul class='gift-points'><li>Other offer</li></ul>");
        assertTrue(read(d,0).isEmpty());
    }
}
