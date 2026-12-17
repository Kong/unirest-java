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

package kong.unirest.core.java;

import kong.unirest.core.Config;
import kong.unirest.core.SseRequestImpl;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SseRequestBuilderTest {

    @Test
    void defaultsAcceptHeaderToEventStream() {
        var request = new SseRequestImpl(new Config(), "http://localhost/events");

        var httpRequest = SseRequestBuilder.getHttpRequest(request);

        assertThat(httpRequest.headers().allValues("Accept"))
                .containsExactly("text/event-stream");
    }

    @Test
    void acceptOverridesDefaultEventStreamHeader() {
        var request = new SseRequestImpl(new Config(), "http://localhost/events")
                .accept("application/x-ndjson");

        var httpRequest = SseRequestBuilder.getHttpRequest(request);

        assertThat(httpRequest.headers().allValues("Accept"))
                .containsExactly("application/x-ndjson");
    }

    @Test
    void headerReplaceOverridesDefaultAcceptHeaderCaseInsensitively() {
        var request = new SseRequestImpl(new Config(), "http://localhost/events")
                .headerReplace("accept", "text/plain");

        var httpRequest = SseRequestBuilder.getHttpRequest(request);

        assertThat(httpRequest.headers().allValues("Accept"))
                .containsExactly("text/plain");
    }
}
