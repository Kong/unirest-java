/**
 * The MIT License
 *
 * Copyright for portions of unirest-java are held by Kong Inc (c) 2013.
 *
 * Permission is hereby granted, free of charge, to any person obtaining
 * a copy of this software and associated documentation files (the
 * "Software"), to deal in the Software without restriction, including
 * without limitation the rights to use, copy, modify, merge, publish,
 * distribute, sublicense, and/or sell copies of the Software, and to
 * permit persons to whom the Software is furnished to do so, subject to
 * the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
 * MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
 * LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION
 * OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION
 * WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */

package kong.unirest.cookies;

import com.google.common.net.InternetDomainName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BrowserLikeCookiePolicyTest {
    CookieManager cookies = new CookieManager(null, new BrowserLikeCookiePolicy());

    @Test
    void doNotSendEvilCookiesFromPublicSuffexes() throws Exception {
        cookies = new CookieManager(null,
                new BrowserLikeCookiePolicy(d -> InternetDomainName.from(d).isPublicSuffix()));

        addCookie("http://evil.co.uk", List.of("session=attacker; Domain=co.uk"));

        assertThat(cookiesSentTo("http://bank.co.uk/")).isEmpty();
        assertThat(cookiesSentTo("http://co.uk/")).isEmpty();
    }

    @Test
    void doesNotAllowPublicSuffixCookieFromExactHostToReachSubdomains() throws Exception {
        cookies = new CookieManager(null,
                new BrowserLikeCookiePolicy(d -> InternetDomainName.from(d).isPublicSuffix()));

        addCookie("http://co.uk/", List.of("session=attacker; Domain=co.uk"));

        assertThat(cookiesSentTo("http://co.uk/")).containsExactly("session=attacker");
        assertThat(cookiesSentTo("http://bank.co.uk/")).isEmpty();
    }

    @Test
    void doesNotStoreCookiesSetForAnotherDomain() throws Exception {
        addCookie("http://evil.example/", List.of("session=attacker; Domain=bank.example"));

        assertThat(cookiesSentTo("http://bank.example/")).isEmpty();
        assertThat(cookiesSentTo("http://evil.example/")).isEmpty();
    }

    @Test
    void doesNotStoreCookiesForADomainThatOnlySharesASuffix() throws Exception {
        addCookie("http://evilbank.example/", List.of("session=attacker; Domain=bank.example"));

        assertThat(cookiesSentTo("http://bank.example/")).isEmpty();
    }

    @Test
    void doesNotStoreCookiesForPartOfAnIpAddress() throws Exception {
        addCookie("http://10.0.0.1/", List.of("session=attacker; Domain=0.0.1"));

        assertThat(cookiesSentTo("http://192.0.0.1/")).isEmpty();
    }

    @Test
    void doesNotStoreCookiesForPartOfALeadingZeroIpAddress() throws Exception {
        addCookie("http://0177.0.0.1/", List.of("session=attacker; Domain=0.1"));

        assertThat(cookiesSentTo("http://127.0.0.1/")).isEmpty();
        assertThat(cookiesSentTo("http://10.0.0.1/")).isEmpty();
    }

    @Test
    void storesCookiesForAnIpAddressHost() throws Exception {
        addCookie("http://10.0.0.1/", List.of("ip=1; Domain=10.0.0.1"));
        addCookie("http://[::1]:8080/", List.of("ipv6=1"));

        assertThat(cookiesSentTo("http://10.0.0.1/")).containsExactly("ip=1");
        assertThat(cookiesSentTo("http://[::1]:8080/")).containsExactly("ipv6=1");
    }

    @Test
    void storesCookiesForTheRequestHost() throws Exception {
        addCookie("http://localhost:8080/get", List.of("color=blue; Domain=localhost", "JSESSIONID=ABC123"));

        assertThat(cookiesSentTo("http://localhost:8080/get")).containsExactlyInAnyOrder("color=blue", "JSESSIONID=ABC123");
    }

    @Test
    void storesCookiesForAParentDomainOfTheRequestHost() throws Exception {
        addCookie("https://api.example.com/", List.of("sub=1; Domain=example.com", "dot=1; Domain=.example.com"));

        assertThat(cookiesSentTo("https://www.example.com/")).containsExactlyInAnyOrder("sub=1", "dot=1");
    }

    @Test
    void rejectsDotlessDomainsThatAreNotTheHost() {
        BrowserLikeCookiePolicy policy = new BrowserLikeCookiePolicy();
        var cookie = new HttpCookie("sid", "1");

        cookie.setDomain("com");
        assertFalse(policy.shouldAccept(URI.create("https://evil.com/"), cookie));

        cookie.setDomain("");
        assertFalse(policy.shouldAccept(URI.create("https://example.com./"), cookie));

        cookie.setDomain("localhost");
        assertTrue(policy.shouldAccept(URI.create("https://localhost/"), cookie));
    }

    private void addCookie(String url, List<String> v1) throws IOException, URISyntaxException {
        cookies.put(new URI(url), Map.of("Set-Cookie", v1));
    }

    private List<String> cookiesSentTo(String uri) throws Exception {
        return cookies.get(new URI(uri), Map.of()).get("Cookie");
    }
}
