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

import kong.unirest.core.BasicResponse;
import kong.unirest.core.Config;
import kong.unirest.core.Empty;
import kong.unirest.core.HttpRequestSummary;
import kong.unirest.core.UnirestException;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.http.HttpHeaders;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JavaResponseTest {

    @Test
    void contentReaderHonorsCharsetFromContentType() throws Exception {
        HttpResponse<InputStream> http = mock(HttpResponse.class);
        when(http.headers()).thenReturn(HttpHeaders.of(
                Map.of("Content-Type", List.of("text/plain; charset=ISO-8859-1")), (a, b) -> true));
        when(http.body()).thenReturn(new ByteArrayInputStream("café".getBytes(StandardCharsets.ISO_8859_1)));

        var response = new JavaResponse(http, new Config(), mock(HttpRequestSummary.class));

        try (var reader = response.getContentReader()) {
            var sb = new StringBuilder();
            int c;
            while ((c = reader.read()) != -1) {
                sb.append((char) c);
            }
            assertThat(sb.toString()).isEqualTo("caf\u00e9");
        }
    }

    @Test
    void contentAsStringFallsBackToDefaultWhenServerCharsetUnsupported() {
        HttpResponse<InputStream> http = mock(HttpResponse.class);
        when(http.headers()).thenReturn(HttpHeaders.of(
                Map.of("Content-Type", List.of("text/plain; charset=utf8mb4")), (a, b) -> true));
        when(http.body()).thenReturn(new ByteArrayInputStream("hello café".getBytes(StandardCharsets.UTF_8)));

        var response = new JavaResponse(http, new Config(), mock(HttpRequestSummary.class));

        assertThat(response.getContentAsString()).isEqualTo("hello caf\u00e9");
    }

    @Test
    void contentAsStringFallsBackToDefaultWhenServerCharsetIllegal() {
        HttpResponse<InputStream> http = mock(HttpResponse.class);
        when(http.headers()).thenReturn(HttpHeaders.of(
                Map.of("Content-Type", List.of("text/plain; charset=bad@charset")), (a, b) -> true));
        when(http.body()).thenReturn(new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8)));

        var response = new JavaResponse(http, new Config(), mock(HttpRequestSummary.class));

        assertThat(response.getContentAsString()).isEqualTo("hello");
    }

    @Test
    void contentReaderFallsBackToDefaultWhenServerCharsetUnsupported() throws Exception {
        HttpResponse<InputStream> http = mock(HttpResponse.class);
        when(http.headers()).thenReturn(HttpHeaders.of(
                Map.of("Content-Type", List.of("text/plain; charset=utf8mb4")), (a, b) -> true));
        when(http.body()).thenReturn(new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8)));

        var response = new JavaResponse(http, new Config(), mock(HttpRequestSummary.class));

        try (var reader = response.getContentReader()) {
            var sb = new StringBuilder();
            int c;
            while ((c = reader.read()) != -1) {
                sb.append((char) c);
            }
            assertThat(sb.toString()).isEqualTo("hello");
        }
    }

    @Test
    void emptyResponseClosesPlainBodyWithoutReadingIt() {
        var body = new TrackedStream("Call me Ishmael.".getBytes(StandardCharsets.UTF_8));

        assertClosedWithoutReading(body, "");
    }

    @Test
    void emptyResponseClosesGzippedBodyWithoutReadingIt() throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var gzip = new GZIPOutputStream(bytes)) {
            gzip.write("Call me Ishmael.".getBytes(StandardCharsets.UTF_8));
        }
        var body = new TrackedStream(bytes.toByteArray());

        assertClosedWithoutReading(body, "gzip");
    }

    @Test
    void emptyResponseClosesMalformedGzipBodyWithoutReadingIt() {
        var body = new TrackedStream("Call me Ishmael.".getBytes(StandardCharsets.UTF_8));

        assertClosedWithoutReading(body, "gzip");
    }

    private static void assertClosedWithoutReading(TrackedStream body, String encoding) {
        HttpResponse<InputStream> http = mock(HttpResponse.class);
        when(http.headers()).thenReturn(HttpHeaders.of(
                Map.of("Content-Encoding", List.of(encoding)), (a, b) -> true));
        when(http.body()).thenReturn(body);

        var response = new BasicResponse<Empty>(new JavaResponse(http, new Config(), mock(HttpRequestSummary.class)));

        assertThat(response.getBody()).isNull();
        assertThat(body.closed).as("closed").isTrue();
        assertThat(body.read).as("read").isFalse();
    }

    private static class TrackedStream extends FilterInputStream {
        private boolean read;
        private boolean closed;

        TrackedStream(byte[] content) {
            super(new ByteArrayInputStream(content));
        }

        @Override
        public int read() throws IOException {
            read = true;
            return super.read();
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            read = true;
            return super.read(b, off, len);
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }

    @Test
    void explicitUnsupportedCharsetStillThrows() {
        HttpResponse<InputStream> http = mock(HttpResponse.class);
        when(http.body()).thenReturn(new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8)));

        var response = new JavaResponse(http, new Config(), mock(HttpRequestSummary.class));

        assertThatThrownBy(() -> response.getContentAsString("utf8mb4"))
                .isInstanceOf(UnirestException.class);
    }

    @Test
    void getContentClosesUnderlyingStreamOnEmptyGzipBody() throws Exception {
        HttpResponse<InputStream> http = mock(HttpResponse.class);
        InputStream body = spy(new ByteArrayInputStream(new byte[0]));
        when(http.headers()).thenReturn(HttpHeaders.of(
                Map.of("Content-Encoding", List.of("gzip")), (a, b) -> true));
        when(http.body()).thenReturn(body);

        var response = new JavaResponse(http, new Config(), mock(HttpRequestSummary.class));

        try (InputStream content = response.getContent()) {
            assertThat(content.readAllBytes()).isEmpty();
        }
        verify(body).close();
    }

    @Test
    void getContentClosesUnderlyingStreamOnInvalidGzipBody() throws Exception {
        HttpResponse<InputStream> http = mock(HttpResponse.class);
        InputStream body = spy(new ByteArrayInputStream("Call me Ishmael".getBytes(StandardCharsets.UTF_8)));
        when(http.headers()).thenReturn(HttpHeaders.of(
                Map.of("Content-Encoding", List.of("gzip")), (a, b) -> true));
        when(http.body()).thenReturn(body);

        var response = new JavaResponse(http, new Config(), mock(HttpRequestSummary.class));

        assertThatThrownBy(response::getContent)
                .isInstanceOf(UnirestException.class);
        verify(body).close();
    }
}
