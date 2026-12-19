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

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class CookieParsingTest {

    @Test
    void blankDomains() {
        var cookie = new Cookie("a=b; domain=");
        assertThat(cookie.getDomain()).isEmpty();
        assertThat(cookie.getName()).isEqualTo("a");
        assertThat(cookie.getValue()).isEqualTo("b");
    }

    @Test
    void malformedPathDoesNotError() {
        var cookie = new Cookie("x=y; path");
        assertThat(cookie.getName()).isEqualTo("x");
        assertThat(cookie.getValue()).isEqualTo("y");
        assertThat(cookie.getPath()).isNull();

    }

    @Test
    void malformedExpiresDoesNotError() {
        var cookie = new Cookie("ishmael=pequod; Expires");
        assertThat(cookie.getName()).isEqualTo("ishmael");
        assertThat(cookie.getValue()).isEqualTo("pequod");
        assertThat(cookie.getExpiration()).isNull();
    }

    @Test
    void malformedMaxAgeDoesNotError() {
        var cookie = new Cookie("ahab=moby; Max-Age");
        assertThat(cookie.getName()).isEqualTo("ahab");
        assertThat(cookie.getValue()).isEqualTo("moby");
        assertThat(cookie.getMaxAge()).isNull();
    }

    @Test
    void badMaxAge(){
        var cookie = new Cookie("a=b; Max-Age=cheese");
        assertThat(cookie.getMaxAge()).isNull();
    }

    @Test
    void cookiesWithEqualsInValues(){
        var cookie = new Cookie("a=b=c;");

        assertThat(cookie.getValue()).isEqualTo("b=c");
    }

    @Test
    void cookiesWithEqualsInAttributeValues(){
        var cookie = new Cookie("a=b;Domain=local=host");
        assertThat(cookie.getDomain()).isEqualTo("local=host");
    }

    @Test
    void parseFull() {
        Cookie c = new Cookie("color=blue;Path=/get;Domain=localhost;Expires=Sun, 05-Jan-2020 15:00:20 GMT;Max-Age=42;HttpOnly");
        assertEquals("blue", c.getValue());
        assertEquals("localhost", c.getDomain());
        assertEquals("/get", c.getPath());
        assertEquals(ZonedDateTime.of(2020,1,5,15,0,20, 0, ZoneId.of("GMT")),
                c.getExpiration());
        assertTrue(c.isHttpOnly());
        assertFalse(c.isSecure());
        assertEquals(42, c.getMaxAge());
        assertNull(c.getSameSite());
    }

    @Test
    void alternateDate() {
        Cookie c = new Cookie("color=blue;Path=/get;Domain=localhost;Expires=Sun, 05 Jan 2020 15:00:20 GMT;Max-Age=42;HttpOnly");
        assertEquals(ZonedDateTime.of(2020,1,5,15,0,20, 0, ZoneId.of("GMT")),
                c.getExpiration());
    }

    @Test
    void partitionFlag() {
        assertFalse(new Cookie("").isPartitioned());
        assertTrue(new Cookie("color=blue;Partitioned;").isPartitioned());
    }

    @Test
    void canSetPartition() {
        var cookie = new Cookie("cookie", "snickerdoodle");
        cookie.setPartitioned(true);
        assertEquals("cookie=snickerdoodle;Partitioned", cookie.toString());
    }

    @Test
    void canSetSecured() {
        var cookie = new Cookie("cookie", "snickerdoodle");
        cookie.setSecured(true);
        assertEquals("cookie=snickerdoodle;Secure", cookie.toString());
    }

    @Test
    void parseBackOutToString() {
        String v = "color=blue;Path=/get;Domain=localhost;Expires=Sun, 05-Jan-2020 15:00:20 GMT;Max-Age=42;HttpOnly;SameSite=Strict";
        Cookie c = new Cookie(v);
        assertEquals(v, c.toString());
    }

    @Test
    void badValuesFOrSameSite(){
        var cookie = new Cookie("a=b;SameSite");
        assertThat(cookie.getSameSite()).isNull();
    }

    @Test
    void sameSite() {
        String v = "color=blue;SameSite=Strict";
        Cookie c = new Cookie(v);
        assertEquals(Cookie.SameSite.Strict, c.getSameSite());
    }

    @Test
    void secure() {
        String v = "color=blue;Secure";
        Cookie c = new Cookie(v);
        assertTrue(c.isSecure());
        assertEquals("color=blue;Secure", c.toString());
    }

    @Test
    void futurePropsDontBreak() {
        String v = "color=blue;TheFuture";
        Cookie c = new Cookie(v);
        assertEquals("color=blue", c.toString());
    }

    @Test
    void emptyValue() {
        String v = "SignOnDefault=; domain=.admin.virginia.edu; path=/; HttpOnly";
        Cookie c = new Cookie(v);
        assertEquals("", c.getValue());
        assertTrue(c.isHttpOnly());
        assertEquals(".admin.virginia.edu", c.getDomain());
    }

    @Test
    void theValieCanBeDoubleQuoted() {
        String v = "SignOnDefault=\" woh \";";
        Cookie c = new Cookie(v);
        assertEquals(" woh ", c.getValue());
    }

    @Test
    void justEmptyQuotes() {
        String v = "SignOnDefault=\"\";";
        Cookie c = new Cookie(v);
        assertEquals("", c.getValue());
    }

    @Test
    void valuesCanHaveEquals() {
        String v = "SignOnDefault====;";
        Cookie c = new Cookie(v);
        assertEquals("===", c.getValue());
    }

    @Test
    void justOneQuote() {
        String v = "SignOnDefault=\";";
        Cookie c = new Cookie(v);
        assertEquals("\"", c.getValue());
    }

    @Test
    void justOneSideOfquotes() {
        String v = "SignOnDefault=\"foo;";
        Cookie c = new Cookie(v);
        assertEquals("\"foo", c.getValue());
    }
}
