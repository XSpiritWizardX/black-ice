import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

// Run with java -ea WebAdTest, optionally with WEB_AD_PUB_ID configured.
public class WebAdTest {
    public static void main(String[] args) throws Exception {
        if(!WebAdTest.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        String pub="pub-1234567890123456", client="ca-"+pub;
        assert Web.publisherId(pub).equals(client);
        assert Web.publisherId(client).equals(client);
        assert Web.publisherId(" "+pub+" ").equals(client);
        assert Web.publisherId(null).isEmpty();
        assert Web.publisherId(client+"/123").isEmpty();
        assert Web.publisherId("<script>").isEmpty();
        assert Web.publisherId("ca-app-pub-1234567890123456").isEmpty();
        assert Web.adTags(client,true).contains("data-adbreak-test=\"on\"");
        assert !Web.adTags(client,false).contains("data-adbreak-test");
        assert !Web.adTags("",false).contains("googlesyndication.com");

        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/",Web::handle);
        server.start();
        try(var http=HttpClient.newHttpClient()) {
            String url="http://127.0.0.1:"+server.getAddress().getPort();
            var home=http.send(HttpRequest.newBuilder(URI.create(url+"/")).build(),HttpResponse.BodyHandlers.ofString());
            var ads=http.send(HttpRequest.newBuilder(URI.create(url+"/ads.txt")).build(),HttpResponse.BodyHandlers.ofString());
            var testPage=http.send(HttpRequest.newBuilder(URI.create(url+"/ad-test")).build(),HttpResponse.BodyHandlers.ofString());
            var js=http.send(HttpRequest.newBuilder(URI.create(url+"/ads.js")).build(),HttpResponse.BodyHandlers.ofString());
            String configured=Web.publisherId(System.getenv("WEB_AD_PUB_ID"));
            assert home.statusCode()==200;
            assert testPage.statusCode()==200;
            assert testPage.headers().firstValue("X-Robots-Tag").orElse("").contains("noindex");
            assert testPage.body().contains("blackIceAdsTestMode=true");
            assert js.statusCode()==200 && js.body().contains("preloadAdBreaks");
            assert home.body().contains("/ads.js");
            assert !home.body().contains("<!-- GOOGLE_ADS -->");
            if(configured.isEmpty()) {
                assert ads.statusCode()==404;
                assert !home.body().contains("googlesyndication.com");
            } else {
                assert ads.statusCode()==200;
                assert ads.body().equals("google.com, "+configured.substring(3)+", DIRECT, f08c47fec0942fa0\n");
                assert home.body().contains("client="+configured);
                assert testPage.body().contains("data-adbreak-test=\"on\"");
                assert home.body().contains("googleAds.tagLoaded()");
                assert home.body().contains("google-adsense-account");
                assert home.body().contains("data-adbreak-test=\"on\"")==Web.adTestMode();
            }
        } finally { server.stop(0); }
        System.out.println("Web ad configuration and HTTP checks passed");
    }
}
