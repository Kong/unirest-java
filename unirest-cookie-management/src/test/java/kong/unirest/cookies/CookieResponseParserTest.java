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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.HttpCookie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class CookieResponseParserTest {
    private final CookieResponseParser parser = new CookieResponseParser();

    @Test
    void maxAgeOverridesExpiresInEitherOrder() {
        var expiresFirst = parser.parse("Set-Cookie", "session=abc; Expires=Wed, 09 Jun 2021 10:18:14 GMT; Max-Age=3600");
        var maxAgeFirst = parser.parse("Set-Cookie", "session=abc; Max-Age=3600; Expires=Wed, 09 Jun 2021 10:18:14 GMT");

        assertThat(expiresFirst).extracting(HttpCookie::getMaxAge).containsExactly(3600L);
        assertThat(maxAgeFirst).extracting(HttpCookie::getMaxAge).containsExactly(3600L);
    }

    @Test
    void negativeMaxAgeExpiresInsteadOfCreatingASessionCookie() {
        var cookies = parser.parse("Set-Cookie", "session=abc; Expires=Wed, 09 Jun 2140 10:18:14 GMT; Max-Age=-1");

        assertThat(cookies).extracting(HttpCookie::getMaxAge).containsExactly(0L);
        assertThat(cookies.get(0).hasExpired()).isTrue();
    }

    @Test
    void lastMaxAgeWinsAndQuotedValuesAreAccepted() {
        var cookies = parser.parse("Set-Cookie", "session=abc; Max-Age=0; mAx-AgE=\"60\"");

        assertThat(cookies).extracting(HttpCookie::getMaxAge).containsExactly(60L);
    }

    @Test
    void separateCookiesGetTheirOwnMaxAgeEvenWithQuotedCommas() {
        var cookies = parser.parse("Set-Cookie2", "first=\"one,two\"; Version=1; Max-Age=60, second=two; Version=1; Max-Age=-1");

        assertThat(cookies).extracting(HttpCookie::getValue).containsExactly("one,two", "two");
        assertThat(cookies).extracting(HttpCookie::getMaxAge).containsExactly(60L, 0L);
    }

    @Test
    void cookieWithoutExpirationRemainsASessionCookie() {
        assertThat(parser.parse("Set-Cookie", "session=abc")).extracting(HttpCookie::getMaxAge).containsExactly(-1L);
    }

    @Test
    void malformedCookieIsRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> parser.parse("Set-Cookie", "session=abc; Max-Age=invalid"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Ahab,Starbuck,Stubb",
            "Ahab,mate=Starbuck",
            "version=1,mate=Starbuck",
            "{\"captain\":\"Ahab\",\"ship\":\"Pequod\"}"
    })
    void setCookieIsOneCookieEvenWithCommas(String value) {
        var cookies = parser.parse("Set-Cookie", "crew=" + value + "; Path=/; Secure; HttpOnly; Max-Age=3600");

        assertThat(cookies).hasSize(1);
        var cookie = cookies.get(0);
        assertThat(cookie.getName()).isEqualTo("crew");
        assertThat(cookie.getValue()).isEqualTo(value);
        assertThat(cookie.getPath()).isEqualTo("/");
        assertThat(cookie.getSecure()).isTrue();
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getMaxAge()).isEqualTo(3600L);
    }

    @Test
    void readsQuotedAttributesAndKeepsTheFirstDomainAndPath() {
        var cookie = parser.parse("Set-Cookie", "ship=\"Pequod\"; DOMAIN=\"Nantucket.example\"; Domain=whale.example; "
                + "path='/deck'; Path=/; Port=\"80,8080\"; SameSite=Lax").get(0);

        assertThat(cookie.getValue()).isEqualTo("Pequod");
        assertThat(cookie.getDomain()).isEqualTo("nantucket.example");
        assertThat(cookie.getPath()).isEqualTo("/deck");
        assertThat(cookie.getPortlist()).isEqualTo("80,8080");
        assertThat(cookie.getSecure()).isFalse();
        assertThat(cookie.isHttpOnly()).isFalse();
    }

    @Test
    void expiresIsUsedWithoutMaxAge() {
        var future = parser.parse("Set-Cookie", "ship=Pequod; Expires=Thu, 09 Jun 2140 10:18:14 GMT").get(0);
        var past = parser.parse("Set-Cookie", "ship=Pequod; Expires=Wed, 09-Jun-2021 10:18:14 GMT").get(0);

        assertThat(future.getMaxAge()).isPositive();
        assertThat(past.getMaxAge()).isZero();
    }

    @Test
    void attributesWithoutAValueAreIgnored() {
        var cookie = parser.parse("Set-Cookie", "ship=Pequod; Domain; Path; Expires; Max-Age").get(0);

        assertThat(cookie.getDomain()).isNull();
        assertThat(cookie.getPath()).isNull();
        assertThat(cookie.getMaxAge()).isEqualTo(-1L);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", ";", "Pequod; Secure", "=Ahab", "first mate=Starbuck", "crew,mate=Starbuck"})
    void headerWithoutAValidNameIsRejected(String header) {
        assertThatIllegalArgumentException().isThrownBy(() -> parser.parse("Set-Cookie", header));
    }
}
