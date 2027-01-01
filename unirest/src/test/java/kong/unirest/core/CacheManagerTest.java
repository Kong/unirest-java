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

import kong.unirest.core.java.Event;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.net.http.WebSocket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;
import java.util.stream.Stream;

import static java.util.concurrent.TimeUnit.SECONDS;
import static kong.unirest.core.HttpMethod.GET;
import static org.junit.jupiter.api.Assertions.*;

class CacheManagerTest {
    Config config = new Config();
    CacheManager cache;
    MockClient client;

    @BeforeEach
    void setUp() {
        cache = new CacheManager();
        client = new MockClient();
    }

    @Test
    void cacheSameRequests() {
        assertSame(
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/"), null, Object.class),
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/"), null, Object.class)
        );

        assertEquals(1, client.invokes);
    }

    @Test
    void cacheSameRequestsAsync() {
        assertSame(
                cache.wrapAsync(client).request(new HttpRequestNoBody(config, GET, "/"), null,null, Empty.class),
                cache.wrapAsync(client).request(new HttpRequestNoBody(config, GET, "/"), null,null, Empty.class)
        );

        assertEquals(1, client.invokes);
    }


    @Test
    void callbackIsCompletedOnAsyncCacheHit() {
        var response = new CompletableFuture<HttpResponse<Object>>();
        client.asyncResponse = response;
        var second = new CompletableFuture<HttpResponse<Object>>();

        cache.wrapAsync(client).request(new HttpRequestNoBody(config, GET, "/"), null, new CompletableFuture<>(), Object.class);
        cache.wrapAsync(client).request(new HttpRequestNoBody(config, GET, "/"), null, second, Object.class);
        var expected = new MockResponse();
        response.complete(expected);

        assertSame(expected, second.getNow(null));
        assertEquals(1, client.invokes);
    }

    @Test
    void failedAsyncRequestsAreNotCached() {
        var response = new CompletableFuture<HttpResponse<Object>>();
        client.asyncResponse = response;

        cache.wrapAsync(client).request(new HttpRequestNoBody(config, GET, "/"), null, new CompletableFuture<>(), Object.class);
        response.completeExceptionally(new UnirestException("boom"));
        cache.wrapAsync(client).request(new HttpRequestNoBody(config, GET, "/"), null, new CompletableFuture<>(), Object.class);

        assertEquals(2, client.invokes);
    }

    @Test
    void failedCacheHitCanBeRetriedFromItsCallback() {
        client = new MockClient() {
            @Override
            public <T> CompletableFuture<HttpResponse<T>> request(HttpRequest request, Function<RawResponse, HttpResponse<T>> transformer,
                                                                 CompletableFuture<HttpResponse<T>> callback, Class<?> resultType) {
                invokes++;
                return callback;
            }
        };
        var wrapped = cache.wrapAsync(client);
        var request = new HttpRequestNoBody(config, GET, "/");
        var first = new CompletableFuture<HttpResponse<Object>>();
        var second = new CompletableFuture<HttpResponse<Object>>();
        var retry = new CompletableFuture<HttpResponse<Object>>();
        second.whenComplete((response, error) -> {
            if (error != null) {
                wrapped.request(request, null, retry, Object.class);
            }
        });

        wrapped.request(request, null, first, Object.class);
        wrapped.request(request, null, second, Object.class);
        first.completeExceptionally(new UnirestException("boom"));

        assertEquals(2, client.invokes);
        assertFalse(retry.isCompletedExceptionally());
    }

    @Test
    void asyncAndSyncrequestsAreDifferent() {
        assertNotSame(
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/"), null, Object.class),
                cache.wrapAsync(client).request(new HttpRequestNoBody(config, GET, "/"), null, null, Object.class)
        );

        assertEquals(2, client.invokes);
    }

    @Test
    void asObjectAsyncWithFunctionDoesNotShareCacheKeyWithJson() {
        var c = new Config().cacheResponses(true).httpClient(client);
        new HttpRequestNoBody(c, GET, "/").asObjectAsync(r -> "x");
        assertEquals(Object.class, client.lastResultType);
    }

    @Test
    void functionAndConsumerRequestsAreNotServedFromTheCache() {
        var c = new Config().cacheResponses(true).httpClient(client);
        new HttpRequestNoBody(c, GET, "/").asObject(r -> "x");
        new HttpRequestNoBody(c, GET, "/").asObject(r -> "x");
        new HttpRequestNoBody(c, GET, "/").thenConsume(r -> { });
        new HttpRequestNoBody(c, GET, "/").thenConsumeAsync(r -> { });
        new HttpRequestNoBody(c, GET, "/").thenConsumeAsync(r -> { });
        assertEquals(5, client.invokes);
    }

    @Test
    void fileDownloadsAreNotServedFromTheCache() {
        var c = new Config().cacheResponses(true).httpClient(client);
        new HttpRequestNoBody(c, GET, "/").asFile("a");
        new HttpRequestNoBody(c, GET, "/").asFile("b");
        new HttpRequestNoBody(c, GET, "/").asFileAsync("a");
        new HttpRequestNoBody(c, GET, "/").asFileAsync("b");
        assertEquals(4, client.invokes);
        assertEquals(File.class, client.lastResultType);
    }

    @Test
    void responsesAreDifferentForDifferentTypes() {
        assertNotSame(
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/"), r -> new StringResponse(new TestRawResponse(config), ""), String.class),
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/"), r -> new BasicResponse(new TestRawResponse(config), ""), Empty.class)
        );

        assertEquals(2, client.invokes);
    }

    @Test
    void requestsWithCollidingHashCodesAreDifferent() {
        assertEquals("/Aa".hashCode(), "/BB".hashCode());

        assertNotSame(
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/Aa"), null, Object.class),
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/BB"), null, Object.class)
        );

        assertEquals(2, client.invokes);
    }

    @Test
    void headersWithCollidingHashCodesAreDifferent() {
        assertNotSame(
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/").header("Authorization", "Aa"), null, Object.class),
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/").header("Authorization", "BB"), null, Object.class)
        );

        assertEquals(2, client.invokes);
    }

    @Test
    void differentResponseEncodingsAreDifferent() {
        assertNotSame(
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/").responseEncoding("UTF-8"), null, String.class),
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/").responseEncoding("ISO-8859-1"), null, String.class)
        );

        assertEquals(2, client.invokes);
    }

    @Test
    void sameResponseEncodingsAreCached() {
        assertSame(
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/").responseEncoding("UTF-8"), null, String.class),
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/").responseEncoding("UTF-8"), null, String.class)
        );

        assertEquals(1, client.invokes);
    }

    @Test
    void differentObjectMappersAreDifferent() {
        assertNotSame(
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/").withObjectMapper(new WhaleMapper()), null, Object.class),
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/").withObjectMapper(new WhaleMapper()), null, Object.class)
        );

        assertEquals(2, client.invokes);
    }

    @Test
    void sameObjectMappersAreCached() {
        var mapper = new WhaleMapper();

        assertSame(
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/").withObjectMapper(mapper), null, Object.class),
                cache.wrap(client).request(new HttpRequestNoBody(config, GET, "/").withObjectMapper(mapper), null, Object.class)
        );

        assertEquals(1, client.invokes);
    }

    @Test
    void requestsInFlightOnOtherThreadsDoNotBreakTheCache() throws Exception {
        CountDownLatch slowStarted = new CountDownLatch(1);
        CountDownLatch slowRelease = new CountDownLatch(1);
        client = new MockClient() {
            @Override
            public <T> HttpResponse<T> request(HttpRequest request, Function<RawResponse, HttpResponse<T>> transformer, Class<?> resultType) {
                if (request.getUrl().equals("/slow")) {
                    slowStarted.countDown();
                    await(slowRelease);
                }
                return super.request(request, transformer, resultType);
            }
        };
        Client wrapped = cache.wrap(client);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<HttpResponse> slow = executor.submit(() -> wrapped.request(new HttpRequestNoBody(config, GET, "/slow"), null, Object.class));
            assertTrue(slowStarted.await(5, SECONDS));

            HttpResponse fast = wrapped.request(new HttpRequestNoBody(config, GET, "/fast"), null, Object.class);
            slowRelease.countDown();

            assertNotNull(slow.get(5, SECONDS));
            assertSame(slow.get(), wrapped.request(new HttpRequestNoBody(config, GET, "/slow"), null, Object.class));
            assertSame(fast, wrapped.request(new HttpRequestNoBody(config, GET, "/fast"), null, Object.class));
            assertEquals(2, client.invokes);
        } finally {
            slowRelease.countDown();
            executor.shutdownNow();
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(5, SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static class WhaleMapper implements ObjectMapper {
        @Override
        public <T> T readValue(String value, Class<T> valueType) {
            return null;
        }

        @Override
        public String writeValue(Object value) {
            return "Moby Dick";
        }
    }

    private static class MockClient implements Client {
        public int invokes = 0;
        public Class<?> lastResultType;
        private CompletableFuture asyncResponse;
        @Override
        public <T> CompletableFuture<HttpResponse<T>> request(HttpRequest request, Function<RawResponse, HttpResponse<T>> transformer, CompletableFuture<HttpResponse<T>> callback, Class<?> resultType) {
            invokes++;
            lastResultType = resultType;
            return asyncResponse == null ? new CompletableFuture<>() : asyncResponse;
        }

        @Override
        public WebSocketResponse websocket(WebSocketRequest request, WebSocket.Listener listener) {
            return null;
        }

        @Override
        public CompletableFuture<Void> sse(SseRequest request, SseHandler handler) {
            return null;
        }

        @Override
        public Stream<Event> sse(SseRequest request) {
            return Stream.empty();
        }

        @Override
        public Object getClient() {
            return null;
        }

        @Override
        public <T> HttpResponse<T> request(HttpRequest request, Function<RawResponse, HttpResponse<T>> transformer, Class<?> resultType) {
            invokes++;
            return new MockResponse();
        }
    }
}