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

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

class CookiePathsTest {
    private final CookiePaths paths = new CookiePaths();

    @Test
    void requestPathPreservesEscapesAndIgnoresQuery() {
        assertThat(paths.requestPath(URI.create("https://example.com/foo%2Fbar?x=1"))).isEqualTo("/foo%2Fbar");
    }

    @Test
    void missingOrRelativeRequestPathDefaultsToRoot() {
        assertThat(paths.requestPath(URI.create("https://example.com"))).isEqualTo("/");
        assertThat(paths.requestPath(URI.create("relative/path"))).isEqualTo("/");
        assertThat(paths.requestPath(URI.create("mailto:user@example.com"))).isEqualTo("/");
    }

    @Test
    void defaultPathExcludesTheLastSlashAndFollowingSegment() {
        assertThat(paths.defaultPath(URI.create("https://example.com/foo/bar"))).isEqualTo("/foo");
        assertThat(paths.defaultPath(URI.create("https://example.com/foo/"))).isEqualTo("/foo");
        assertThat(paths.defaultPath(URI.create("https://example.com/foo%2Fbar/page"))).isEqualTo("/foo%2Fbar");
        assertThat(paths.defaultPath(URI.create("https://example.com/foo"))).isEqualTo("/");
        assertThat(paths.defaultPath(URI.create("https://example.com"))).isEqualTo("/");
    }

    @Test
    void matchingRequiresAnExactPathOrSlashBoundary() {
        assertThat(paths.matches("/foo", "/foo")).isTrue();
        assertThat(paths.matches("/foo/bar", "/foo")).isTrue();
        assertThat(paths.matches("/foobar", "/foo")).isFalse();
    }

    @Test
    void trailingSlashMatchesDescendantsButNotTheParent() {
        assertThat(paths.matches("/foo/bar", "/foo/")).isTrue();
        assertThat(paths.matches("/foo", "/foo/")).isFalse();
        assertThat(paths.matches("/foo", "/")).isTrue();
    }

    @Test
    void nullPathsDoNotMatch() {
        assertThat(paths.matches(null, "/")).isFalse();
        assertThat(paths.matches("/", null)).isFalse();
    }
}
