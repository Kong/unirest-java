## Mocking WebSockets
Once a `MockClient` is registered, `Unirest.webSocket(url).connect(listener)` opens an in-memory connection instead of a real one. The listener you pass to `connect` is your client side listener. It can be any `WebSocket.Listener`, including the one your production code uses. The mock creates the server side for you.

| To do this | Use |
|---|---|
| Send a message to the client as the server | `mock.serversSocket().getSocket()` |
| Check what the client sent to the server | `mock.serversSocket().getListener()` |

No expectations are needed. Messages are delivered immediately on the calling thread, and `onOpen` has been called on both sides by the time `connect` returns.

The server and `MockListener` are independent of each other. You can use the server with any client listener, and you can use `MockListener` with or without the server. They are described separately below.

### Using the Mock Server
The examples in this section test the listener below, which greets the server when the connection opens, records the text it receives, and replies to `ping`. It is an ordinary `WebSocket.Listener` and does not depend on anything in the mocking library.

```java
class ExampleListener implements WebSocket.Listener {
    final List<String> received = new ArrayList<>();

    @Override
    public void onOpen(WebSocket webSocket) {
        webSocket.sendText("hello", true);
        WebSocket.Listener.super.onOpen(webSocket);
    }

    @Override
    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
        received.add(data.toString());
        if ("ping".contentEquals(data)) {
            webSocket.sendText("pong", true);
        }
        return WebSocket.Listener.super.onText(webSocket, data, last);
    }
}
```

#### Verifying Messages Sent by the Client
The server side listener records what it receives, so you can assert on it. The `last` flag must match the one that was sent.

```java
    @Test
    void clientSendsMessages() throws Exception {
        MockClient mock = MockClient.register();

        WebSocket socket = Unirest.webSocket("ws://zombo.com")
                .connect(new ExampleListener())
                .socket()
                .get();

        socket.sendText("You can do anything!", true);

        var server = mock.serversSocket().getListener();
        server.assertReceivedMessage("hello", true);
        server.assertReceivedMessage("You can do anything!", true);
    }
```

#### Sending Messages from the Server
Use the server side socket to push messages to the client, then assert on how your listener reacted.

```java
    @Test
    void serverSendsMessages() {
        MockClient mock = MockClient.register();
        var listener = new ExampleListener();
        Unirest.webSocket("ws://zombo.com").connect(listener);

        mock.serversSocket().getSocket().sendText("ping", true);

        assertEquals(List.of("ping"), listener.received);
        mock.serversSocket().getListener().assertReceivedMessage("pong", true);
    }
```

To test a server initiated close, call `mock.serversSocket().getSocket().sendClose(statusCode, reason)`.

### Using MockListener
`MockListener` is a ready made `WebSocket.Listener` that records everything it receives and has assertion methods for checking it. The mock server uses one for its side of the connection, which is why `mock.serversSocket().getListener()` can be asserted on directly. You can also use a `MockListener` as the client listener when you only want to observe what the server sent and don't have a listener of your own to test.

| Method | Verifies |
|---|---|
| `assertIsOpen()` | the connection has been opened and not closed |
| `assertReceivedMessage(message, last)` | a text (`String`) or binary (`ByteBuffer`) message was received with the same `last` flag |
| `assertPing(buffer)` | the most recent ping had this content |
| `assertPong(buffer)` | the most recent pong had this content |
| `assertIsClosed(status, reason)` | the connection was closed with this status code and reason |

A failed assertion throws a `UnirestAssertion`. A `MockListener` automatically answers every ping with a pong.

#### Text Messages
```java
    @Test
    void listenerReceivesText() {
        MockClient mock = MockClient.register();
        var listener = new MockListener();
        Unirest.webSocket("ws://zombo.com").connect(listener);

        listener.assertIsOpen();

        mock.serversSocket().getSocket().sendText("Welcome to zombo.com", true);

        listener.assertReceivedMessage("Welcome to zombo.com", true);
    }
```

#### Binary Messages
Binary messages are compared using `ByteBuffer.equals`, which only considers the bytes remaining in the buffer. The mock passes your buffer to the listener without copying it, so send a `duplicate()` if the receiver might read from it.

```java
    @Test
    void binaryMessages() throws Exception {
        MockClient mock = MockClient.register();
        var bytes = ByteBuffer.wrap("hi".getBytes(StandardCharsets.UTF_8));

        WebSocket socket = Unirest.webSocket("ws://zombo.com")
                .connect(new MockListener())
                .socket()
                .get();

        socket.sendBinary(bytes.duplicate(), true);

        mock.serversSocket().getListener().assertReceivedMessage(bytes, true);
    }
```

#### Ping, Pong and Close
```java
    @Test
    void pingAndClose() throws Exception {
        MockClient mock = MockClient.register();
        var listener = new MockListener();
        var payload = ByteBuffer.wrap("are you there?".getBytes(StandardCharsets.UTF_8));

        WebSocket socket = Unirest.webSocket("ws://zombo.com")
                .connect(listener)
                .socket()
                .get();

        socket.sendPing(payload);

        mock.serversSocket().getListener().assertPing(payload);
        listener.assertPong(payload);

        socket.sendClose(WebSocket.NORMAL_CLOSURE, "goodbye");

        mock.serversSocket().getListener().assertIsClosed(WebSocket.NORMAL_CLOSURE, "goodbye");
    }
```

### Limitations
* Any URL is accepted. The URL, headers and query parameters are not matched or verified, and `verifyAll` does not check WebSockets.
* `serversSocket()` returns only the most recent connection. It throws a `UnirestException` if there is none.
* Closing or aborting does not stop later messages from being delivered. `isInputClosed()` and `isOutputClosed()` always return `false`.
* `request(n)` does nothing, so back pressure is not simulated.
* `getSubprotocol()` always returns `null`.
* Connection failures are not simulated and `onError` is never called by the mock.

Call `MockClient.clear()` after each test to remove the mock from the static instance.
