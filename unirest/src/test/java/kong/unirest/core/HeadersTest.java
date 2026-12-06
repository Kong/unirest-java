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

import java.util.List;
import java.util.Locale;

import static java.util.Arrays.asList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class HeadersTest {
    private static final Locale defaultLocale = Locale.getDefault();

    private final String ls = System.lineSeparator();

    @AfterEach
    void tearDown() {
        Locale.setDefault(defaultLocale);
    }

    @Test
    void sizeCountsNamesThatDifferOnlyByCaseOnce_whenDefaultLocaleIsTurkish() {
        Locale.setDefault(Locale.forLanguageTag("tr"));

        Headers h = new Headers();
        h.add("ACCEPT-ENCODING", "gzip");
        h.add("accept-encoding", "br");

        assertEquals(1, h.size());
    }

    @Test
    void canGetHeaders() {
        Headers headers = new Headers();
        headers.add("Accepts","application/json");

        Header h = headers.all().get(0);

        assertEquals("Accepts", h.getName());
        assertEquals("application/json", h.getValue());
    }

    @Test
    void cookieRejectsSemicolonInNameOrValue() {
        Headers h = new Headers();

        assertThrows(IllegalArgumentException.class, () -> h.cookie(new Cookie("lang", "en; session=attacker")));
        assertThrows(IllegalArgumentException.class, () -> h.cookie(new Cookie("session=attacker; lang", "en")));
        assertEquals(0, h.size());

        h.cookie(new Cookie("lang", "\"en, fr\""));
        assertEquals("lang=\"en, fr\"", h.getFirst("cookie"));
    }

    @Test
    void dontBombOnNull(){
        Headers h = new Headers();
        h.add(null, "application/json");

        assertEquals(0, h.size());
    }

    @Test
    void toStringOverride() {
        Headers h  = new Headers();
        h.add("a", "1");
        h.add(null, "2");
        h.add("c", () -> "3");
        h.add("d", (String) null);

        String toString = h.toString();
        assertEquals("a: 1" + ls +
                "c: 3" + ls +
                "d: ", toString);
    }

    @Test
    void headersAreEqualIfEntryListIsEqual() {
        Headers h  = new Headers();
        h.add("Accepts", "application/json");

        Headers j  = new Headers();
        j.add("Accepts", "application/json");

        assertEquals(h, j);
    }

    @Test
    void headersAreEqualIfEntryListIsEqual_orderMatters() {
        Headers h  = new Headers();
        h.add("Accepts", "application/json");
        h.add("Content-Type", "application/xml");

        Headers j  = new Headers();
        j.add("Content-Type", "application/xml");
        j.add("Accepts", "application/json");

        assertNotEquals(h, j);
    }

    @Test
    void canCreateHeadersFromACollection() {
        Headers h = new Headers(asList(
                new Headers.Entry("Accepts", "application/json"),
                new Headers.Entry("Content-Type", "application/xml"))
        );

        assertEquals("application/json", h.getFirst("Accepts"));
        assertEquals("application/xml", h.getFirst("Content-Type"));
    }

    @Test
    void headersCanBeNull() {
        var h = new Headers();
        h.add("foo", (String) null);
        assertEquals(List.of(""), h.get("foo"));
    }

    @Test
    void headersCanBeNull2() {
        var headers = new Headers();
        headers.add("header1", "value");
        headers.add("header2", (String) null);
        assertEquals(2, headers.size());
    }

    @Test
    void mergeHeaders() {
        var h1 = new Headers();
        h1.add("foo", "bar");

        var h2 = new Headers();
        h2.add("baz", "qux");

        h1.putAll(h2);

        assertThat(h1.size()).isEqualTo(2);
        assertThat(h1.getFirst("foo")).isEqualTo("bar");
        assertThat(h1.getFirst("baz")).isEqualTo("qux");
    }

    @Test
    void nullIsIgnored() {
        var h = new Headers();
        h.putAll((Headers) null);
        assertTrue(true, "no NPE was thrown");
    }

    @Test
    void headersAreNotCaseSensitive() {
        var h1 = new Headers();
        h1.add(null, "boo");
        h1.add("Accept", "json");
        h1.add("accept", "xml");
        assertThat(h1.get("accept"))
                .containsExactlyInAnyOrder("json", "xml");
        assertThat(h1.size()).isEqualTo(1);
    }
}