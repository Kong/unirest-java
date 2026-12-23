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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class PagingBehaviorTest {

    public static final HttpRequest REQUEST = mock(HttpRequest.class);

    @Test
    void changeScheme() {
        var last = new Path("https://example.com");
        var next = new Path("http://example.com");

        assertThat(PagingBehavior.STOP_ON_ORIGIN_CHANGE.accept(last, last, REQUEST)).isTrue();
        assertThat(PagingBehavior.STOP_ON_ORIGIN_CHANGE.accept(last, next, REQUEST)).isFalse();
        assertThat(PagingBehavior.CONTINUE.accept(last, next, REQUEST)).isTrue();
    }

    @Test
    void changeDomain() {
        var last = new Path("https://example.com");
        var next = new Path("https://somewhere.else.com");

        assertThat(PagingBehavior.STOP_ON_ORIGIN_CHANGE.accept(last, last, REQUEST)).isTrue();
        assertThat(PagingBehavior.STOP_ON_ORIGIN_CHANGE.accept(last, next, REQUEST)).isFalse();
        assertThat(PagingBehavior.CONTINUE.accept(last, next, REQUEST)).isTrue();
    }

    @Test
    void changePort() {
        var last = new Path("https://example.com:8082");
        var next = new Path("https://example.com:42");

        assertThat(PagingBehavior.STOP_ON_ORIGIN_CHANGE.accept(last, last, REQUEST)).isTrue();
        assertThat(PagingBehavior.STOP_ON_ORIGIN_CHANGE.accept(last, next, REQUEST)).isFalse();
        assertThat(PagingBehavior.CONTINUE.accept(last, next, REQUEST)).isTrue();
    }

    @Test
    void nothingElseMatters() {
        var last = new Path("https://example.com/some/path?also=this");
        var next = new Path("https://example.com/some/other/path#fraggy");

        assertThat(PagingBehavior.STOP_ON_ORIGIN_CHANGE.accept(last, last, REQUEST)).isTrue();
        assertThat(PagingBehavior.STOP_ON_ORIGIN_CHANGE.accept(last, next, REQUEST)).isTrue();
        assertThat(PagingBehavior.CONTINUE.accept(last, next, REQUEST)).isTrue();
    }
}