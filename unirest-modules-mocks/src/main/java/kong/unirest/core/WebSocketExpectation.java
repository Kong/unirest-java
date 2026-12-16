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

public class WebSocketExpectation {
    private final Headers headers = new Headers();
    private final Path path;
    private Throwable thenThrow = null;
    private boolean wasMatched;
    private int matchCount = 0;

    /**
     * Creates a new WebSocketExpectation from a URL
     * @param url the url
     */
    public WebSocketExpectation(String url) {
        this.path = new Path(url);
    }

    /**
     * Adds a header to the expectation
     * @param key the key
     * @param value the value
     * @return this WebSocketExpectation
     */
    public WebSocketExpectation header(String key, String value) {
        this.headers.add(key, value);
        return this;
    }

    /**
     * Adds a query string to the expectation
     * @param key the key
     * @param value the value
     * @return this WebSocketExpectation
     */
    public WebSocketExpectation queryString(String key, String value) {
        path.queryString(key, value);
        return this;
    }

    /**
     * On match with a request puts this exception in the Socket future
     * @param t a throwable to return
     * @return this WebSocketExpectation
     */
    public WebSocketExpectation thenThrow(Throwable t) {
        thenThrow = t;
        return this;
    }

    /**
     * Match this expectation with a WebSocketRequest
     * this currently matches on URL and headers EXACTLY
     * Matching puts this instance into a matched state until
     * the next time a match is attempted
     *
     * @param request a websocket request
     * @return bool indicator if the match was successful
     */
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

    /**
     * Verify that this expectation is in a matched state
     * @throws UnirestAssertion if the last matched request failed or it has never been matched
     */
    public void verify() {
        if (!wasMatched()) {
            throw new UnirestAssertion("Missing WebSocket Connection for: %s", toString());
        }
    }

    /**
     * Verify that this expectation has been matched a specific number of Times.
     * @param times the times you want to compare to the count of invocations for this instance
     * @throws UnirestAssertion on failure
     */
    public void verify(Times times) {
        var match = times.matches(matchCount);
        if(!match.isSuccess()){
            throw new UnirestAssertion(match.getMessage());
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

    /**
     * Handles the connection of the socket based on the expectations.
     * If the expectation is successful this returns the completed future of the socket
     * If an exception is expected will throw a completed failed future with the exception
     * @param clientSocket the socket to connect
     * @return a CompletableFuture&le;WebSocket&gt; which may be completed exceptionally
     */
    public CompletableFuture<WebSocket> connect(MockWebSocket clientSocket) {
        if (thenThrow != null) {
            return CompletableFuture.failedFuture(thenThrow);
        } else {
            return CompletableFuture.completedFuture(clientSocket);
        }
    }
}
