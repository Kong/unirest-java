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
import org.junit.jupiter.api.Test;

import java.net.CookieStore;
import java.net.HttpCookie;
import java.net.URI;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CookieRequestHeadersTest {
    private final CookiePaths paths = mock(CookiePaths.class);
    private final CookiePorts ports = mock(CookiePorts.class);
    private final CookieStore store = mock(CookieStore.class);
    private final CookieRequestHeaders headers = new CookieRequestHeaders(paths, ports);

    @BeforeEach
    void setup() {
        when(paths.requestPath(any())).thenReturn("/foo");
        when(paths.matches(any(), any())).thenReturn(true);
        when(ports.matchesRequest(any(), any())).thenReturn(true);
    }

    @Test
    void matchingCookiesAreOrderedByPathLength() {
        var uri = URI.create("https://example.com/foo");
        var root = cookie("root", "/");
        var nested = cookie("nested", "/foo");
        var other = cookie("other", "/bar");
        when(store.get(uri)).thenReturn(List.of(root, nested, other));
        when(paths.matches("/foo", "/bar")).thenReturn(false);

        assertThat(headers.create(uri, store).get("Cookie")).containsExactly("nested=value", "root=value");
    }

    @Test
    void secureAndHttpOnlyCookiesRequireTheRightScheme() {
        var secure = cookie("secure", "/");
        secure.setSecure(true);
        var httpOnly = cookie("private", "/");
        httpOnly.setHttpOnly(true);
        var ordinary = cookie("ordinary", "/");
        when(store.get(any())).thenReturn(List.of(secure, httpOnly, ordinary));

        assertThat(headers.create(URI.create("https://example.com/foo"), store).get("Cookie"))
                .containsExactly("secure=value", "private=value", "ordinary=value");
        assertThat(headers.create(URI.create("http://example.com/foo"), store).get("Cookie"))
                .containsExactly("private=value", "ordinary=value");
        assertThat(headers.create(URI.create("ftp://example.com/foo"), store).get("Cookie"))
                .containsExactly("ordinary=value");
    }

    @Test
    void injectedPortRulesCanExcludeCookies() {
        var uri = URI.create("https://example.com/foo");
        var cookie = cookie("session", "/foo");
        when(store.get(uri)).thenReturn(List.of(cookie));
        when(ports.matchesRequest(uri, cookie)).thenReturn(false);

        assertThat(headers.create(uri, store).get("Cookie")).isEmpty();
        when(ports.matchesRequest(uri, cookie)).thenReturn(true);
        assertThat(headers.create(uri, store).get("Cookie")).containsExactly("session=value");
    }

    @Test
    void versionedCookiesAreSentWithoutLegacyMetadata() {
        var uri = URI.create("https://example.com/foo");
        var upper = cookie("SID", "/");
        upper.setVersion(1);
        upper.setDomain("example.com");
        var lower = cookie("sid", "/");
        lower.setVersion(1);
        lower.setDomain("example.com");
        when(store.get(uri)).thenReturn(List.of(upper, lower));

        assertThat(headers.create(uri, store).get("Cookie"))
                .containsExactly("SID=value", "sid=value");
    }

    @Test
    void valuesContainingEqualsOrEmptyValuesArePreserved() {
        var uri = URI.create("https://example.com/foo");
        var token = new HttpCookie("token", "a=b");
        token.setPath("/");
        var empty = new HttpCookie("empty", "");
        empty.setPath("/");
        when(store.get(uri)).thenReturn(List.of(token, empty));

        assertThat(headers.create(uri, store).get("Cookie")).containsExactly("token=a=b", "empty=");
    }

    private HttpCookie cookie(String name, String path) {
        var cookie = new HttpCookie(name, "value");
        cookie.setVersion(0);
        cookie.setPath(path);
        return cookie;
    }
}
