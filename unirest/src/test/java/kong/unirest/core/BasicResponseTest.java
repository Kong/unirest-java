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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class BasicResponseTest {

    @Test
    void closesRawResponseContentStream() {
        var closed = new AtomicBoolean(false);
        var stream = new ByteArrayInputStream("Call me Ishmael.".getBytes(StandardCharsets.UTF_8)) {
            @Override
            public void close() throws IOException {
                closed.set(true);
                super.close();
            }
        };
        var raw = new TestRawResponse(new Config()) {
            @Override
            public boolean hasContent() {
                return true;
            }

            @Override
            public InputStream getContent() {
                return stream;
            }
        };

        var response = new BasicResponse<Empty>(raw);

        assertThat(response.getBody()).isNull();
        assertThat(closed).isTrue();
    }

    @Test
    void handlesNoContentWithoutCallingGetContent() {
        var getContentCalled = new AtomicBoolean(false);
        var raw = new TestRawResponse(new Config()) {
            @Override
            public boolean hasContent() {
                return false;
            }

            @Override
            public InputStream getContent() {
                getContentCalled.set(true);
                return null;
            }
        };

        var response = new BasicResponse<Empty>(raw);

        assertThat(response.getBody()).isNull();
        assertThat(getContentCalled).isFalse();
    }

    @Test
    void handlesNullContentStream() {
        var raw = new TestRawResponse(new Config()) {
            @Override
            public boolean hasContent() {
                return true;
            }

            @Override
            public InputStream getContent() {
                return null;
            }
        };

        assertThatCode(() -> new BasicResponse<Empty>(raw)).doesNotThrowAnyException();
    }

    @Test
    void ignoresIOExceptionWhenClosingContentStream() {
        var stream = new ByteArrayInputStream("Pequod".getBytes(StandardCharsets.UTF_8)) {
            @Override
            public void close() throws IOException {
                throw new IOException("close failed");
            }
        };
        var raw = new TestRawResponse(new Config()) {
            @Override
            public boolean hasContent() {
                return true;
            }

            @Override
            public InputStream getContent() {
                return stream;
            }
        };

        assertThatCode(() -> new BasicResponse<Empty>(raw)).doesNotThrowAnyException();
    }

    @Test
    void ignoresUnirestExceptionWhenOpeningContentStream() {
        var raw = new TestRawResponse(new Config()) {
            @Override
            public boolean hasContent() {
                return true;
            }

            @Override
            public InputStream getContent() {
                throw new UnirestException("invalid gzip header");
            }
        };

        assertThatCode(() -> new BasicResponse<Empty>(raw)).doesNotThrowAnyException();
    }

    @Test
    void mapKeepsTheParsingError() {
        var response = failedToParse(new IllegalStateException("There she blows!"));

        var mapped = response.map(body -> "Queequeg");

        assertThat(mapped.getParsingError())
                .isPresent()
                .isEqualTo(response.getParsingError());
    }

    @Test
    void mapWithoutAParsingErrorDoesNotAddOne() {
        var response = new BasicResponse<>(new TestRawResponse(new Config()), "Call me Ishmael.");

        var mapped = response.map(String::length);

        assertThat(mapped.getParsingError()).isEmpty();
    }

    @Test
    void ifFailureKeepsTheOriginalCauseOfTheParsingError() {
        var cause = new IllegalStateException("There she blows!");
        var causes = new ArrayList<Throwable>();

        failedToParse(cause).ifFailure(String.class, r -> causes.add(r.getParsingError().get().getCause()));

        assertThat(causes).containsExactly(cause);
    }

    private BasicResponse<String> failedToParse(RuntimeException cause) {
        return new BasicResponse<>(new TestRawResponse(new Config()), "Call me Ishmael.", cause);
    }
}
