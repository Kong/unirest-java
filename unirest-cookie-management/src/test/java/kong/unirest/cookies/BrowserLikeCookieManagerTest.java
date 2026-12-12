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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static kong.unirest.cookies.Bakery.*;
import static org.assertj.core.api.Assertions.assertThat;

class BrowserLikeCookieManagerTest {
    BrowserLikeCookieManager manager;

    @BeforeEach
    void setup(){
        manager = new BrowserLikeCookieManager();
    }

    @Test
    void usesTheConfiguredCookiePolicy() throws Exception {
        plantCrossDomainCookie(manager);

        assertThat(cookiesSentTo(manager, "http://bank.example/")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
                "session=abc",
                "session=abc; Domain=bank.example",
                "session=abc; Max-Age=60",
                "session=abc; Domain=bank.example; Max-Age=60"
    })
    void cookiesAreNotSentToAHostThatOnlySharesASuffix(String cookie) throws Exception {
        setCookies(manager, "http://bank.example/", cookie);

        assertThat(cookiesSentTo(manager, "http://notbank.example/")).as(cookie).isEmpty();
    }

    @Test
    void cookiesFromAnIpAreNotSentToAnotherIpThatEndsTheSame() throws Exception {
        setCookies(manager, "http://10.0.0.1/", "session=abc");

        assertThat(cookiesSentTo(manager, "http://110.0.0.1/")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "session=abc; Domain=bank.example",
            "session=abc; Domain=.bank.example"})
    void cookiesAreStillSentToTheirDomainAndSubdomains(String cookie) throws Exception {
        setCookies(manager, "http://bank.example/", cookie);

        assertThat(cookiesSentTo(manager, "http://bank.example/")).as(cookie).containsExactly("session=abc");
        assertThat(cookiesSentTo(manager, "http://BANK.example/")).as(cookie).containsExactly("session=abc");
        assertThat(cookiesSentTo(manager, "http://www.bank.example/")).as(cookie).containsExactly("session=abc");
    }

    @Test
    void secureCookiesAreNotAcceptedFromAnInsecureResponse() throws Exception {
        setCookies(manager, "http://bank.example/", "session=attacker; Secure");

        assertThat(cookiesSentTo(manager, "https://bank.example/")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
                "session=attacker",
                "session=attacker; Path=/account",
                "session=attacker; Domain=bank.example",
                "session=attacker; Domain=www.bank.example"
    })
    void anInsecureResponseCannotReplaceASecureCookie(String cookie) throws Exception {
        setCookies(manager, "https://www.bank.example/", "session=abc; Domain=bank.example; Secure");
        setCookies(manager, "http://www.bank.example/account", cookie);

        assertThat(cookiesSentTo(manager, "https://www.bank.example/account"))
                .as(cookie)
                .containsExactly("session=abc");
    }

    @Test
    void secureCookiesStillWorkOverHttps() throws Exception {
        setCookies(manager, "https://bank.example/", "session=abc; Secure");
        setCookies(manager, "http://bank.example/", "lang=en");
        setCookies(manager, "https://bank.example/", "session=def; Secure");

        assertThat(cookiesSentTo(manager, "https://bank.example/"))
                .containsExactlyInAnyOrder("session=def", "lang=en");

        assertThat(cookiesSentTo(manager, "http://bank.example/"))
                .containsExactly("lang=en");
    }

    // These are requirements that need to be complete before we are
    // truly "browser" like

    // RFC 6265 §§5.3–5.4
    @Test @Disabled
    void hostOnlyCookiesAreNotSentToSubdomains() throws Exception {
        setCookies(manager, "http://bank.example/", "session=abc");

        assertThat(cookiesSentTo(manager, "http://bank.example/"))
                .containsExactly("session=abc");

        assertThat(cookiesSentTo(manager, "http://www.bank.example/"))
                .isEmpty();
    }
}
