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

package kong.tests;

import kong.unirest.core.*;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AsyncTest extends Base {

    @Test
    void canExpectAsync() throws Exception {
        client.expect(HttpMethod.GET, path).thenReturn("Hey Ma");

        String body = Unirest.get(path).asStringAsync().get().getBody();

        assertEquals("Hey Ma", body);

        client.verifyAll();
    }


    @Test
    void callbackReceivesTheMockedResponse() throws Exception {
        client.expect(HttpMethod.GET, path).thenReturn("Hey Ma");
        var received = new CompletableFuture<HttpResponse<String>>();

        Unirest.get(path).asStringAsync(response -> {
            received.complete(response);
        });

        // times out if the callback is never invoked
        assertEquals("Hey Ma", received.get(5, TimeUnit.SECONDS).getBody());
        client.verifyAll();
    }

    @Test
    void callbackIsToldAboutFailures() throws Exception {
        client.expect(HttpMethod.GET, path).thenReturn(() -> {
            throw new UnirestException("boom");
        });
        var received = new CompletableFuture<UnirestException>();

        Unirest.get(path).asStringAsync(new Callback<>() {
            @Override
            public void completed(HttpResponse<String> response) {
                received.completeExceptionally(new AssertionError("expected a failure"));
            }

            @Override
            public void failed(UnirestException e) {
                received.complete(e);
            }
        });

        var error = received.get(5, TimeUnit.SECONDS);
        assertEquals(true, error.getMessage().contains("boom"));
    }
}
