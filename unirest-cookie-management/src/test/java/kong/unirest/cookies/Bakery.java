package kong.unirest.cookies;

import java.io.IOException;
import java.net.CookieHandler;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Map;

public class Bakery {
    static void plantCrossDomainCookie(CookieHandler cookies) throws Exception {
        setCookies(cookies, "http://evil.example/", "session=attacker; Domain=bank.example");
    }

    static List<String> cookiesSentTo(CookieHandler cookies, String uri) throws Exception {
        return cookies.get(new URI(uri), Map.of()).get("Cookie");
    }

    static void setCookies(CookieHandler cookies, String url, String e1) throws IOException, URISyntaxException {
        cookies.put(new URI(url), Map.of("Set-Cookie", List.of(e1)));
    }
}
