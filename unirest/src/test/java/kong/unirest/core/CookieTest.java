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
package kong.unirest.core;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class CookieTest {
    private static final Locale defaultLocale = Locale.getDefault();

    @AfterEach
    void tearDown() {
        Locale.setDefault(defaultLocale);
    }

    @Test
    void headerSerielizationOnlyIncludesNameAndValue(){
        var cookie = new Cookie("name", "value");
        cookie.setDomain("domain");
        cookie.setHttpOnly(true);

        assertThat(cookie.toHeaderValue())
                .isEqualTo("name=value");
    }

    @Test
    void attributeNamesAreCaseInsensitive_whenDefaultLocaleIsTurkish() {
        Locale.setDefault(Locale.forLanguageTag("tr"));

        var cookie = new Cookie("sid=42; DOMAIN=example.com; PATH=/admin; SAMESITE=Strict; PARTITIONED; SECURE; HTTPONLY");

        assertThat(cookie.getDomain()).isEqualTo("example.com");
        assertThat(cookie.getPath()).isEqualTo("/admin");
        assertThat(cookie.getSameSite()).isEqualTo(Cookie.SameSite.Strict);
        assertThat(cookie.isPartitioned()).isTrue();
        assertThat(cookie.isSecure()).isTrue();
        assertThat(cookie.isHttpOnly()).isTrue();
    }

    @Test
    void expiresWithoutAValueIsIgnored() {
        var cookie = new Cookie("captain=Ahab; Expires; Path=/pequod");

        assertThat(cookie.getName()).isEqualTo("captain");
        assertThat(cookie.getValue()).isEqualTo("Ahab");
        assertThat(cookie.getExpiration()).isNull();
        assertThat(cookie.getPath()).isEqualTo("/pequod");
    }

    @Test
    void maxAgeWithoutAValueIsIgnored() {
        var cookie = new Cookie("mate=Starbuck; Max-Age; HttpOnly");

        assertThat(cookie.getName()).isEqualTo("mate");
        assertThat(cookie.getValue()).isEqualTo("Starbuck");
        assertThat(cookie.getMaxAge()).isNull();
        assertThat(cookie.isHttpOnly()).isTrue();
    }

}