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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class MockListenerTest {
    WebSocket socket;
    MockListener listener;

    @BeforeEach
    void setUp() {
        socket = mock(WebSocket.class);
        listener = new MockListener();
    }

    @Test
    void assertPing() {
        var wrap = ByteBuffer.wrap("hi".getBytes());

        assertThatThrownBy(() -> listener.assertPing(wrap))
                .hasMessage("Expected Ping Call with buffer java.nio.HeapByteBuffer[pos=0 lim=2 cap=2] but got null");

        listener.onPing(socket, wrap);

        listener.assertPing(wrap);

        verify(socket).sendPong(wrap);
    }

    @Test
    void assertPong() {
        var wrap = ByteBuffer.wrap("hi".getBytes());

        assertThatThrownBy(() -> listener.assertPong(wrap))
                .hasMessage("Expected Pong Message java.nio.HeapByteBuffer[pos=0 lim=2 cap=2] but got null");

        listener.onPong(socket, wrap);

        listener.assertPong(wrap);
    }

    @Test
    void assertClosed() {
        listener.onOpen(socket);

        assertThatThrownBy(() -> listener.assertIsClosed(418, "I am a teapot"))
                .hasMessage("Expected to be closed but was not");

        listener.onClose(socket, 418, "I am a teapot");

        assertThatThrownBy(() -> listener.assertIsClosed(400, "Sad"))
                .hasMessage("Incorrect Closed Status/Message. Expected [400 : Sad] but got [418 : I am a teapot]");

        listener.assertIsClosed(418, "I am a teapot");
    }

    @Test
    void assertTextMessage() {
        assertThatThrownBy(() -> listener.assertReceivedMessage("Hail Sithis!", false))
                .hasMessage("Did not receive any message: Message{data=Hail Sithis!, last=false}\n" +
                        "but received: \n" +
                        "[]");

        listener.onText(socket, "Hail Sithis!", true);

        assertThatThrownBy(() -> listener.assertReceivedMessage("Hail Sithis!", false))
                .hasMessage("Did not receive any message: Message{data=Hail Sithis!, last=false}\n" +
                        "but received: \n" +
                        "[Message{data=Hail Sithis!, last=true}]");

        listener.assertReceivedMessage("Hail Sithis!", true);
    }

    @Test
    void assertBinaryMessage() {
        var buf = ByteBuffer.wrap("Hail Sithis!".getBytes());

        assertThatThrownBy(() -> listener.assertReceivedMessage(buf, false))
                .hasMessage("Did not receive any message: Message{data=java.nio.HeapByteBuffer[pos=0 lim=12 cap=12], last=false}\n" +
                        "but received: \n" +
                        "[]");

        listener.onBinary(socket, buf, true);

        assertThatThrownBy(() -> listener.assertReceivedMessage(buf, false))
                .hasMessage("Did not receive any message: Message{data=java.nio.HeapByteBuffer[pos=0 lim=12 cap=12], last=false}\n" +
                        "but received: \n" +
                        "[Message{data=java.nio.HeapByteBuffer[pos=0 lim=12 cap=12], last=true}]");

        listener.assertReceivedMessage(buf, true);
    }

    @Test
    void assertOpen() {
        assertThatThrownBy(() -> listener.assertIsOpen())
                .hasMessage("Expected socket to be open but was closed.");

        listener.onOpen(socket);

        listener.assertIsOpen();
    }

    @Test
    void assertErrors(){
        var ohNoes = new RuntimeException("oh noes");
        listener.onError(socket, new UnirestException("no match"));

        assertThatThrownBy(() -> listener.asserRecievedError(ohNoes))
                .hasMessage("Expected throwable was passed to onError but none found:\n" +
                        "Expected:java.lang.RuntimeException: oh noes\n" +
                        "Found: [kong.unirest.core.UnirestException: no match]");

        listener.onError(socket, ohNoes);

        listener.asserRecievedError(ohNoes);
    }

    @Test
    void assertErrorsMatching(){
        listener.onError(socket, new UnirestException("no match"));

        Predicate<Throwable> matcher = e -> e.getMessage().equals("oh noes");
        assertThatThrownBy(() ->
                listener.asserRecievedErrorMatching(matcher))
                .hasMessage("Expected matching throwable was passed to onError but none found:\n" +
                        "Found: [kong.unirest.core.UnirestException: no match]");

        listener.onError(socket, new RuntimeException("oh noes"));

        listener.asserRecievedErrorMatching(matcher);
    }

    @Test
    void assertWasNeverOpened() {
        listener.assertWasOpened(Times.never());

        listener.onOpen(socket);
        listener.onOpen(socket);

        assertThatThrownBy(() -> listener.assertWasOpened(Times.exactly(1)))
                .hasMessage("Expected exactly 1 invocations but got 2");
    }

}