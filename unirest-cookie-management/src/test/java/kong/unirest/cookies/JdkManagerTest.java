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
