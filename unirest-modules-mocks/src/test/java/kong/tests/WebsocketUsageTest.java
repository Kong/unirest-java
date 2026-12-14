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

import kong.unirest.core.MockListener;
import org.junit.jupiter.api.Test;

import static kong.unirest.core.Unirest.webSocket;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class WebsocketUsageTest extends Base {

    private MockListener ml = new MockListener();

    @Test
    void validateRoute(){
        client.expectWS("ws://localhost").thenReturn(200);

        verifyFails("Missing WebSocket Connection for: {path=ws://localhost, headers=}");

        webSocket("ws://localhost").connect(ml);

        client.verifyAll();
    }

    @Test
    void matchingQueryParams(){
        client.expectWS("ws://localhost").queryString("foo", "bar").thenReturn(200);

        verifyFails("Missing WebSocket Connection for: {path=ws://localhost?foo=bar, headers=}");

        webSocket("ws://localhost").connect(ml);

        verifyFails("Missing WebSocket Connection for: {path=ws://localhost?foo=bar, headers=}");

        webSocket("ws://localhost").queryString("foo", "bar").connect(ml);

        client.verifyAll(); //<< does not throw!
    }

    @Test
    void matchingHeaders(){
        client.expectWS("ws://localhost").header("foo", "bar").thenReturn(200);

        verifyFails("Missing WebSocket Connection for: {path=ws://localhost, headers=foo: bar}");

        webSocket("ws://localhost").connect(ml);

        verifyFails("Missing WebSocket Connection for: {path=ws://localhost, headers=foo: bar}");

        webSocket("ws://localhost").header("foo", "bar").connect(ml);

        client.verifyAll(); //<< does not throw!
    }

    private void verifyFails(String message) {
        assertThatThrownBy(() -> client.verifyAll())
                .hasMessage(message);
    }

    @Test
    void failureBroadcastsToListener() {
        client.expectWS("ws://localhost").thenReturn(200);

        var listener = new MockListener();
        webSocket("ws://localhost?im=unexpected").connect(listener);

        listener.asserRecievedError("Unexpected request denied by unirest mock client");
    }
}
