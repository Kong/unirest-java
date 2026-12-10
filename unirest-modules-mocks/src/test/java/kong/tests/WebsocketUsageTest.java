package kong.tests;

import kong.unirest.core.MockListener;
import kong.unirest.core.Unirest;
import org.junit.jupiter.api.Test;

public class WebsocketUsageTest extends Base {

    @Test
    void validateRoute() {
        client.expectWS("ws://localhost").thenReturn(200);

        var listener = new MockListener();
        Unirest.webSocket("ws://localhost")
                .connect(listener)
                .socket();

        client.serversSocket().getSocket()

    }

    @Test
    void routeIsRequired() {
        client.expectWS("ws://localhost").thenReturn(200);

        var listener = new MockListener();
        Unirest.webSocket("ws://derp")
                .connect(listener)
                .socket();

        listener.asserRecievedError("Unexpected request denied by unirest mock client");
    }

    @Test
    void queryStringCanBeExpected() throws Exception {
        client.expectWS("ws://localhost")
                .queryString("piggly","wiggly")
                .thenReturn(200);

        var listener = new MockListener();
        Unirest.webSocket("ws://localhost")
                  .header("hoover", "ball")
                  .connect(listener)
                  .socket();

        listener.asserRecievedError("Unexpected request denied by unirest mock client");
    }

    @Test
    void headersCanBeExpected() {
        client.expectWS("ws://localhost")
                .header("hoover", "ball")
                .queryString("piggly","wiggly")
                .thenReturn(200);

        var listener = new MockListener();
        Unirest.webSocket("ws://localhost")
                .header("hoover", "ball")
                .queryString("piggly","wiggly")
                .connect(listener)
                .socket();

        listener.asserRecievedError("Unexpected request denied by unirest mock client");
    }
}
