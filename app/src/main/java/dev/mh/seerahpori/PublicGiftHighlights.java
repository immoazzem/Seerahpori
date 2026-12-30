package dev.mh.seerahpori;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;

/** Extract only plain publisher bullets from one public gift card, never shared perks or actions.
 * The caller independently binds the card to a unique visible course-details link and title. */
final class PublicGiftHighlights {
    private PublicGiftHighlights() {}
    private static final Pattern HIDDEN = Pattern.compile(
        "(?:^|;)\\s*(?:display\\s*:\\s*none|visibility\\s*:\\s*(?:hidden|collapse)|content-visibility\\s*:\\s*hidden)\\s*(?:!\\s*important\\s*)?(?:;|$)",
        Pattern.CASE_INSENSITIVE);
    private static boolean unavailable(Element n) {
        String name = n.normalName();
        return n.hasAttr("hidden") || n.hasAttr("inert") || n.hasAttr("disabled") || n.hasAttr("onclick")
            || "true".equalsIgnoreCase(n.attr("aria-hidden").trim())
            || "true".equalsIgnoreCase(n.attr("aria-disabled").trim())
            || name.equals("form") || name.equals("button") || name.equals("template") || name.equals("noscript")
            || HIDDEN.matcher(n.attr("style")).find();
    }
    private static boolean checkIcon(Element icon) {
        if (!icon.normalName().equals("svg") || !icon.hasClass("lucide-check")
            || !"true".equalsIgnoreCase(icon.attr("aria-hidden").trim()) || !icon.text().isEmpty()
            || icon.childrenSize() != 1) return false;
        Element path = icon.child(0);
        return path.normalName().equals("path") && path.childrenSize() == 0;
    }
    private static Element only(Element root, String css) {
        List<Element> found = root.select(css);
        return found.size() == 1 ? found.get(0) : null;
    }
    static List<String> read(Document doc, Element card, String shelfUrl) {
        List<String> none = Collections.emptyList();
        if (!shelfUrl.equals(doc.location()) || card.ownerDocument() != doc) return none;
        int canonicals = 0;
        for (Element link : doc.select("link[rel]")) {
            for (String rel : link.attr("rel").toLowerCase(Locale.ROOT).trim().split("\\s+")) {
                if (rel.equals("canonical") && (++canonicals > 1 || link.parent() != doc.head()
                    || !link.attr("href").equals(shelfUrl))) return none;
            }
        }
        Element main = only(doc,"main");
        Element grid = main == null ? null : only(main,"div.gift-wrap > ul.gift-grid");
        if (grid == null || !card.normalName().equals("article") || !card.hasClass("gift-offer")
            || card.parent() == null || !card.parent().normalName().equals("li")
            || card.parent().parent() != grid || card.closest("main") != main) return none;
        Element body = only(card,"div.gift-offer__body");
        Element list = only(card,".gift-points");
        if (body == null || body.parent() != card || list == null || !list.normalName().equals("ul")
            || list.parent() != body || list.childrenSize() < 1 || list.childrenSize() > 10) return none;
        for (Element n = list; n != null; n = n.parent()) if (unavailable(n)) return none;
        List<String> points = new ArrayList<>();
        for (Node node : list.childNodes()) {
            if (node instanceof TextNode && ((TextNode) node).isBlank()) continue;
            if (!(node instanceof Element)) return none;
            Element row = (Element) node;
            if (!row.normalName().equals("li") || unavailable(row) || row.childrenSize() > 1) return none;
            for (Node part : row.childNodes()) {
                if (!(part instanceof TextNode) && (!(part instanceof Element) || !checkIcon((Element) part))) return none;
            }
            String line = row.ownText().trim();
            if (line.isEmpty() || line.length() > 400 || points.contains(line)) return none;
            points.add(line);
        }
        return Collections.unmodifiableList(points);
    }
}
