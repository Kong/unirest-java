package kong.unirest.cookies;

import org.junit.jupiter.api.Test;

import java.net.CookieManager;
import java.net.CookiePolicy;

import static kong.unirest.cookies.Bakery.cookiesSentTo;
import static kong.unirest.cookies.Bakery.setCookies;
import static org.assertj.core.api.Assertions.assertThat;

public class JdkManagerTest {
    @Test
    void canAcceptsAllCookies() throws Exception {
        var cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);

        Bakery.plantCrossDomainCookie(cookies);

        assertThat(cookiesSentTo(cookies, "http://bank.example/"))
                .containsExactly("session=attacker");
    }

    @Test
    void theDefaultPolicyOnlyAcceptsCookiesFromTheHostTheRequestWentTo() throws Exception {
        var cookies = new CookieManager();

        setCookies(cookies, "http://www.bank.example/", "session=abc; Domain=bank.example");

        assertThat(cookiesSentTo(cookies, "http://bank.example/")).isEmpty();
        assertThat(cookiesSentTo(cookies, "http://www.bank.example/")).isEmpty();
    }

    @Test
    void acceptNoneCookies() throws Exception {
        var cookies = new CookieManager(null, CookiePolicy.ACCEPT_NONE);

        setCookies(cookies, "http://bank.example/", "session=abc");

        assertThat(cookiesSentTo(cookies, "http://bank.example/")).isEmpty();
    }
}
