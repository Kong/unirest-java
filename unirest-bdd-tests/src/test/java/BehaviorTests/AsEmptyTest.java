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

package BehaviorTests;

import kong.unirest.core.Empty;
import kong.unirest.core.Unirest;
import kong.unirest.core.java.JavaClient;
import org.junit.jupiter.api.Test;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;


class AsEmptyTest extends BddTest {
    private final AtomicBoolean streamClosed = new AtomicBoolean(false);
    private final AtomicBoolean streamRead = new AtomicBoolean(false);

    @Test
    void asEmptyParams() {
        Unirest.get(MockServer.ERROR_RESPONSE)
                .asEmpty()
                .ifFailure(response -> {
                    assertEquals(400, response.getStatus());
                })
                .ifSuccess(s -> fail("fail"));
    }

    @Test
    void canDoAEmptyRequestThatDoesNotParseBodyAtAll() {
        MockServer.addResponseHeader("Content-Type", "json");
        var res = Unirest.get(MockServer.GET).asEmpty();

        assertNull(res.getBody());
        assertEquals(200, res.getStatus());
        assertEquals("json;charset=utf-8", res.getHeaders().getFirst("Content-Type"));
    }

    @Test
    void canDoEmptyAsync() throws Exception {
        MockServer.addResponseHeader("Content-Type", "json");
        var res = Unirest.get(MockServer.GET).asEmptyAsync().get();

        assertNull(res.getBody());
        assertEquals(200, res.getStatus());
        assertEquals("json;charset=utf-8", res.getHeaders().getFirst("Content-Type"));
    }

    @Test
    void canDoEmptyAsyncWithCallback() {
        MockServer.addResponseHeader("Content-Type", "json;charset=utf-8");

        Unirest.get(MockServer.GET)
                .asEmptyAsync(res -> {
                    assertNull(res.getBody());
                    assertEquals(200, res.getStatus());
                    assertEquals("json;charset=utf-8", res.getHeaders().getFirst("Content-Type"));
                    asyncSuccess();
                });

        assertAsync();
    }

    @Test
    void asEmptyClosesUnderlyingResponseStream() throws Exception {
        trackResponseStream();

        assertClosedWithoutReading(Unirest.get(MockServer.GET).asEmpty());
    }

    @Test
    void asEmptyAsyncClosesUnderlyingResponseStream() throws Exception {
        trackResponseStream();

        assertClosedWithoutReading(Unirest.get(MockServer.GET).asEmptyAsync().get());
    }

    @Test
    void asEmptyClosesGzippedResponseWithoutReadingIt() throws Exception {
        trackResponseStream();

        assertClosedWithoutReading(Unirest.get(MockServer.GZIP).asEmpty());
    }

    @Test
    void asEmptyAsyncClosesGzippedResponseWithoutReadingIt() throws Exception {
        trackResponseStream();

        assertClosedWithoutReading(Unirest.get(MockServer.GZIP).asEmptyAsync().get());
    }

    @Test
    void asEmptyClosesMalformedGzipResponse() throws Exception {
        MockServer.addResponseHeader("Content-Encoding", "gzip");
        trackResponseStream();

        assertClosedWithoutReading(Unirest.get(MockServer.GET).asEmpty());
    }

    @Test
    void asEmptyAsyncClosesMalformedGzipResponse() throws Exception {
        MockServer.addResponseHeader("Content-Encoding", "gzip");
        trackResponseStream();

        assertClosedWithoutReading(Unirest.get(MockServer.GET).asEmptyAsync().get());
    }

    private void assertClosedWithoutReading(kong.unirest.core.HttpResponse<Empty> res) {
        assertEquals(200, res.getStatus());
        assertNull(res.getBody());
        assertTrue(streamClosed.get(), "the underlying response InputStream must be closed");
        assertFalse(streamRead.get(), "the underlying response InputStream must not be read");
    }

    @SuppressWarnings("unchecked")
    private void trackResponseStream() throws Exception {
        var realClient = HttpClient.newHttpClient();
        var trackingClient = mock(HttpClient.class, delegatesTo(realClient));
        doAnswer(invocation -> {
            HttpResponse<InputStream> response = realClient.send(invocation.getArgument(0), invocation.getArgument(1));
            return wrapResponse(response);
        }).when(trackingClient).send(any(), any());
        doAnswer(invocation -> {
            CompletableFuture<HttpResponse<InputStream>> future = realClient.sendAsync(invocation.getArgument(0), invocation.getArgument(1));
            return future.thenApply(this::wrapResponse);
        }).when(trackingClient).sendAsync(any(), any());
        Unirest.config().httpClient(cfg -> new JavaClient(cfg, trackingClient));
    }

    @SuppressWarnings("unchecked")
    private HttpResponse<InputStream> wrapResponse(HttpResponse<InputStream> delegate) {
        var trackedStream = new FilterInputStream(delegate.body()) {
            @Override
            public int read() throws IOException {
                streamRead.set(true);
                return super.read();
            }

            @Override
            public int read(byte[] b, int off, int len) throws IOException {
                streamRead.set(true);
                return super.read(b, off, len);
            }

            @Override
            public void close() throws IOException {
                streamClosed.set(true);
                super.close();
            }
        };
        var wrapped = (HttpResponse<InputStream>) mock(HttpResponse.class, delegatesTo(delegate));
        doAnswer(invocation -> trackedStream).when(wrapped).body();
        return wrapped;
    }
}
