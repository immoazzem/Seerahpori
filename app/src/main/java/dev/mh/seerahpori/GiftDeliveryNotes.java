package dev.mh.seerahpori;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;

/** Public, shelf-wide delivery explanations. Never interpret these as a receipt or a course term. */
final class GiftDeliveryNotes {
    private GiftDeliveryNotes() {}
    private static final Map<String,String> NONE = Collections.emptyMap();
    private static boolean elementsOnly(Element e) {
        for (Node n : e.childNodes())
            if (!(n instanceof Element) && !(n instanceof TextNode && ((TextNode)n).isBlank())) return false;
        return true;
    }
    private static boolean shown(Element e) {
        for (; e != null; e=e.parent()) {
            if (e.hasAttr("hidden") || e.hasAttr("inert") || e.hasAttr("style") || e.hasAttr("onclick")
                || e.hasAttr("role") || e.hasAttr("tabindex") || e.hasAttr("disabled")
                || "true".equalsIgnoreCase(e.attr("aria-hidden").trim()) || "true".equalsIgnoreCase(e.attr("aria-disabled").trim())
                || e.is("a,button,form,template,noscript")) return false;
        }
        return true;
    }
    private static String leaf(Element e,String tag) {
        if (!e.normalName().equals(tag) || !shown(e)) return "";
        for (Node n:e.childNodes()) if (!(n instanceof TextNode)) return "";
        String text=e.ownText(); return text.length()<=500 ? text : "";
    }
    static Map<String,String> read(Document doc,String url) {
        if (!url.equals(doc.location()) || !"https://www.seerahpori.com/gift".equals(url)) return NONE;
        int canon=0;
        for(Element link:doc.select("link[rel]")) {
            for(String token:link.attr("rel").toLowerCase(Locale.ROOT).trim().split("\\s+")) {
                if ("canonical".equals(token) && (++canon>1 || link.parent()!=doc.head() || !url.equals(link.absUrl("href")))) return NONE;
            }
        }
        if (doc.select("main").size()!=1 || doc.select("main > div.gift-wrap").size()!=1) return NONE;
        var lists=doc.select("main > div.gift-wrap > ul.gift-perks");
        if (lists.size()!=1) return NONE;
        Element list=lists.first(), grid=list.previousElementSibling();
        if(grid==null || !grid.is("ul.gift-grid") || !shown(list) || !elementsOnly(list)
            || list.childrenSize()<1 || list.childrenSize()>10) return NONE;
        Map<String,String> notes=new LinkedHashMap<>();
        for(Element row:list.children()) {
            if(!row.normalName().equals("li") || !elementsOnly(row) || row.childrenSize()!=2) return NONE;
            Element icon=row.child(0), pair=row.child(1);
            if(!icon.is("span.gift-perks__icon") || !"true".equals(icon.attr("aria-hidden")) ||
                !pair.normalName().equals("span") || !elementsOnly(pair) || pair.childrenSize()!=2) return NONE;
            String title=leaf(pair.child(0),"strong"), detail=leaf(pair.child(1),"small");
            if(title.isEmpty() || detail.isEmpty() || notes.put(title,detail)!=null) return NONE;
        }
        return Collections.unmodifiableMap(notes);
    }
}
