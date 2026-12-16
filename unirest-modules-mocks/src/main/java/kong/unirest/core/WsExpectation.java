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

import java.net.http.WebSocket;
import java.util.concurrent.CompletableFuture;

public class WsExpectation {
    private final Headers headers = new Headers();
    private final Path path;
    private Throwable thenThrow = null;
    private boolean wasMatched;
    private int matchCount = 0;


    public WsExpectation(String url) {
        this.path = new Path(url);
    }

    public WsExpectation header(String key, String value) {
        this.headers.add(key, value);
        return this;
    }

    public WsExpectation queryString(String key, String value) {
        path.queryString(key, value);
        return this;
    }

    public WsExpectation thenThrow(Throwable t) {
        thenThrow = t;
        return this;
    }


    public boolean matches(WebSocketRequest request) {
        this.wasMatched = false;
        if (path.toString().equals(request.getUrl())) {
            if (headers.equals(request.getHeaders())) {
                this.wasMatched = true;
                this.matchCount++;
                return true;
            }
        }
        return false;
    }

    public void verify() {
        if (!wasMatched()) {
            throw new UnirestAssertion("Missing WebSocket Connection for: %s", toString());
        }
    }

    private boolean wasMatched() {
        return wasMatched;
    }

    @Override
    public String toString() {
        return "{" +
                "path=" + path +
                ", headers=" + headers +
                '}';
    }

    public CompletableFuture<WebSocket> connect(MockWebSocket clientSocket, WebSocket.Listener listener) {
        if (thenThrow != null) {
            return CompletableFuture.failedFuture(thenThrow);
        } else {
            return CompletableFuture.completedFuture(clientSocket);
        }
    }

    public void verify(Times times) {
        var match = times.matches(matchCount);
        if(!match.isSuccess()){
            throw new UnirestAssertion(match.getMessage());
        }
    }

}
