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
import kong.unirest.core.MockWebSocket;
import kong.unirest.core.Unirest;
import kong.unirest.core.UnirestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutionException;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WebsocketTest extends Base {
    WebSocket clientSocket;
    MockListener clientListener;

    MockWebSocket serverSocket;
    MockListener serverListener;

    @BeforeEach
    void setup() throws ExecutionException, InterruptedException {
        clientListener = new MockListener();
        clientSocket = Unirest.webSocket("ws://localhost")
                .connect(clientListener)
                .socket().get();

        //mockListener = client.serversSocket().getListener();
        serverSocket = client.serversSocket().getSocket();
        serverListener = client.serversSocket().getListener();
    }


    @Test
    void resetClearsServerSocket() {
        assertThat(client.serversSocket()).isNotNull();

        client.reset();

        assertThatThrownBy(() -> client.serversSocket())
                .isInstanceOf(UnirestException.class)
                .hasMessage("No Socket Yet Established");
    }

    @Test
    void serverSendsMessages() {
        clientSocket.sendText("Welcome to zombo.com", true);

        serverListener.assertReceivedMessage("Welcome to zombo.com", true);
    }

    @Test
    void clientSendsMessages() throws Exception {
        clientSocket.sendText("You can do anything!", true);
        clientSocket.sendText("Anything at all!", true);

        serverListener
                .assertIsOpen()
                .assertReceivedMessage("You can do anything!", true)
                .assertReceivedMessage("Anything at all!", true);
    }

    @Test
    void binaryMessages() {
        var bytes = ByteBuffer.wrap("hi".getBytes(UTF_8));

        clientSocket.sendBinary(bytes.duplicate(), true);

        serverListener
                .assertReceivedMessage(bytes, true);
    }

    @Test
    void pingAndClose() {
        var payload = ByteBuffer.wrap("are you there?".getBytes(UTF_8));

        clientSocket.sendPing(payload);

        serverListener.assertPing(payload);
        clientListener.assertPong(payload);

        clientSocket.sendClose(WebSocket.NORMAL_CLOSURE, "goodbye");

        serverListener
                .assertIsClosed(WebSocket.NORMAL_CLOSURE, "goodbye");
    }
}
