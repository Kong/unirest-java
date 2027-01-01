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

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class FailedResponseTest {
    private final Exception cause = new Exception("The Pequod sank");
    private final FailedResponse<String> response = new FailedResponse<>(cause);

    @Test
    void mapKeepsTheFailureWithTheMappedBody() {
        var mapped = response.map(body -> body == null ? 0 : body.length());

        assertThat(mapped.getBody()).isZero();
        assertThat(mapped.isSuccess()).isFalse();
        assertThat(mapped.getParsingError().orElseThrow()).hasCause(cause);
    }

    @Test
    void mapCanReturnANullBody() {
        var mapped = response.map(body -> body);

        assertThat(mapped.getBody()).isNull();
        assertThat(mapped.getStatus()).isEqualTo(542);
    }

    @Test
    void canMapTheFallbackBodyAgain() {
        var mapped = response.map(body -> "Ishmael").map(String::length);

        assertThat(mapped.mapBody(Object::toString)).isEqualTo("7");
    }

    @Test
    void typedFailureReceivesAResponseWithNoErrorBody() {
        var failure = new AtomicReference<HttpResponse<Integer>>();

        assertThat(response.ifFailure(Integer.class, failure::set)).isSameAs(response);

        assertThat(failure.get().getStatus()).isEqualTo(542);
        assertThat(failure.get().getBody()).isNull();
        assertThat(failure.get().getParsingError().orElseThrow()).hasCause(cause);
    }
}
