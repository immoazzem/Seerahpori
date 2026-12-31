import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

/** Independent anonymous oracle: strict public course path, no cookies or account. */
public class SeerahFaqOracle {
    static String enc(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
    static Element only(Element e, String css) {
        var found=e.select(css);
        if(found.size()!=1) throw new IllegalStateException("Source selector changed: "+css);
        return found.get(0);
    }
    public static void main(String[] args) throws Exception {
        String path="/scholarship/course/seerah-shikkha", url="https://www.seerahpori.com"+path;
        var response=Jsoup.connect(url).header("Cache-Control","no-cache").followRedirects(false).timeout(20000).execute();
        if(response.statusCode()!=200 || !response.url().toString().equals(url)) throw new IllegalStateException("Source route changed");
        var doc=response.parse();
        if(!only(doc,"head link[rel=canonical]").attr("href").equals(path)) throw new IllegalStateException("Canonical changed");
        System.out.println(enc(only(doc,"main #course .ssp-course__card h3").text()));
        var rows=only(doc,"main section.ssp-faq > .faq").children();
        if(rows.size()!=6) throw new IllegalStateException("Expected six public FAQ rows; got "+rows.size());
        for(int i=0;i<rows.size();i++) {
            var row=rows.get(i);
            if(!row.normalName().equals("details")) throw new IllegalStateException("Unexpected FAQ child");
            if(row.hasAttr("open")!=(i==0)) throw new IllegalStateException("Default selection changed");
            System.out.println(enc(only(row,"summary").ownText())+"\t"+enc(only(row,"p").text()));
        }
    }
}
