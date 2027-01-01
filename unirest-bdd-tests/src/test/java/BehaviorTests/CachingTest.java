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

package BehaviorTests;

import kong.unirest.core.Clock;
import kong.unirest.core.GenericType;
import kong.unirest.core.HttpResponse;
import kong.unirest.core.JsonNode;
import kong.unirest.core.ObjectMapper;
import kong.unirest.core.Unirest;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static com.google.common.collect.ImmutableMap.of;
import static kong.unirest.core.Cache.builder;
import static org.junit.jupiter.api.Assertions.*;

class CachingTest extends BddTest {

    @Test
    void doesNotCacheByDefault() {
        Unirest.get(MockServer.GET).asEmpty();
        Unirest.get(MockServer.GET).asEmpty();

        assertEquals(2,  MockServer.timesCalled);
    }

    @Test
    void canCacheResponsesForEqualRequests() {
        Unirest.config().cacheResponses(true);

        var r1 = Unirest.get(MockServer.GET).asObject(RequestCapture.class).getBody().requestId;
        var r2 = Unirest.get(MockServer.GET).asObject(RequestCapture.class).getBody().requestId;

        assertEquals(1,  MockServer.timesCalled);
        assertEquals(r1, r2);
    }

    @Test
    void cachingDoesNotDropSseStreams() {
        Unirest.config().cacheResponses(true);
        MockServer.Sse.keepAlive(false);
        MockServer.Sse.queueEvent("1", "message", "hi mom");

        var events = Unirest.sse(MockServer.SSE)
                .connect()
                .collect(Collectors.toList());

        assertEquals(2, events.size());
        assertEquals("hi mom", events.get(1).data());
    }

    @Test
    void queryAlsoCaches() {
        Unirest.config().cacheResponses(true);

        var r1 = Unirest.get(MockServer.QUERY).asObject(RequestCapture.class).getBody().requestId;
        var r2 = Unirest.get(MockServer.QUERY).asObject(RequestCapture.class).getBody().requestId;

        assertEquals(1,  MockServer.timesCalled);
        assertEquals(r1, r2);
    }

    @Test
    void requestsWithCollidingHashCodesAreNotCachedTogether() {
        Unirest.config().cacheResponses(true);

        var r1 = Unirest.get(MockServer.GET).queryString("q", "Aa").asObject(RequestCapture.class).getBody();
        var r2 = Unirest.get(MockServer.GET).queryString("q", "BB").asObject(RequestCapture.class).getBody();

        assertEquals(2,  MockServer.timesCalled);
        assertNotEquals(r1.requestId, r2.requestId);
        r2.assertParam("q", "BB");
    }

    @Test
    void requestsWithDifferentBodiesAreNotCachedTogether() {
        Unirest.config().cacheResponses(true);

        var r1 = Unirest.post(MockServer.POST).body("{\"user\":\"alice\"}").asObject(RequestCapture.class).getBody();
        var r2 = Unirest.post(MockServer.POST).body("{\"user\":\"bob\"}").asObject(RequestCapture.class).getBody();

        assertEquals(2,  MockServer.timesCalled);
        assertNotEquals(r1.requestId, r2.requestId);
        r2.assertBody("{\"user\":\"bob\"}");
    }

    @Test
    void requestsWithDifferentFormFieldsAreNotCachedTogether() {
        Unirest.config().cacheResponses(true);

        var r1 = Unirest.post(MockServer.POST).field("user", "alice").field("password", "right").asObject(RequestCapture.class).getBody();
        var r2 = Unirest.post(MockServer.POST).field("user", "alice").field("password", "wrong").asObject(RequestCapture.class).getBody();

        assertEquals(2,  MockServer.timesCalled);
        assertNotEquals(r1.requestId, r2.requestId);
        r2.assertParam("password", "wrong");
    }

    @Test
    void requestsWithEqualBodiesAreCached() {
        Unirest.config().cacheResponses(true);

        var r1 = Unirest.post(MockServer.POST).body("{\"user\":\"alice\"}").asObject(RequestCapture.class).getBody();
        var r2 = Unirest.post(MockServer.POST).body("{\"user\":\"alice\"}").asObject(RequestCapture.class).getBody();
        var r3 = Unirest.post(MockServer.POST).field("user", "alice").asObject(RequestCapture.class).getBody();
        var r4 = Unirest.post(MockServer.POST).field("user", "alice").asObject(RequestCapture.class).getBody();

        assertEquals(2,  MockServer.timesCalled);
        assertEquals(r1.requestId, r2.requestId);
        assertEquals(r3.requestId, r4.requestId);
    }

    @Test
    void canCacheResponsesForEqualRequests_async() throws Exception {
        Unirest.config().cacheResponses(true);

        var r1 = Unirest.get(MockServer.GET).asObjectAsync(RequestCapture.class).get().getBody().requestId;
        var r2 = Unirest.get(MockServer.GET).asObjectAsync(RequestCapture.class).get().getBody().requestId;

        assertEquals(1,  MockServer.timesCalled);
        assertEquals(r1, r2);
    }

    @Test
    void callbacksAreCalledForCachedAsyncResponses() throws Exception {
        Unirest.config().cacheResponses(true);
        var called = new CountDownLatch(1);

        Unirest.get(MockServer.GET).asStringAsync().get();
        Unirest.get(MockServer.GET).asStringAsync(r -> called.countDown());

        assertTrue(called.await(5, TimeUnit.SECONDS));
        assertEquals(1,  MockServer.timesCalled);
    }

    @Test
    void theSameRequestForDifferentTypesAreDifferent() {
        Unirest.config().cacheResponses(true);

        assertSame(
                Unirest.get(MockServer.GET).asString(),
                Unirest.get(MockServer.GET).asString()
        );

        assertNotSame(
                Unirest.get(MockServer.GET).asString(),
                Unirest.get(MockServer.GET).asObject(RequestCapture.class)
        );

        assertEquals(2, MockServer.timesCalled);
    }

    @Test
    void allTheTypesAreUniqueSnowflakes() {
        Unirest.config().cacheResponses(true);

        assertNull(Unirest.get(MockServer.GET).asEmpty().getBody());
        assertNull(Unirest.get(MockServer.GET).asEmpty().getBody());
        assertNotNull(Unirest.get(MockServer.GET).asObject(RequestCapture.class).getBody());
        assertNotNull(Unirest.get(MockServer.GET).asObject(RequestCapture.class).getBody());
        assertNotNull(Unirest.get(MockServer.GET).asString().getBody());
        assertNotNull(Unirest.get(MockServer.GET).asString().getBody());
        assertNotNull(Unirest.get(MockServer.GET).asJson().getBody());
        assertNotNull(Unirest.get(MockServer.GET).asJson().getBody());
        assertNotNull(Unirest.get(MockServer.GET).asBytes().getBody());
        assertNotNull(Unirest.get(MockServer.GET).asBytes().getBody());

        assertEquals(5, MockServer.timesCalled);
    }

    @Test
    void canSetAMaxDepthOfCache() {
        Unirest.config().cacheResponses(builder().depth(5));

        IntStream.range(0,10).forEach(i -> {
            Unirest.get(MockServer.GET).queryString("no",i).asEmpty();
            Unirest.get(MockServer.GET).queryString("no",i).asEmpty();
        });

        IntStream.range(5,10).forEach(i -> {
            Unirest.get(MockServer.GET).queryString("no",i).asEmpty();
            Unirest.get(MockServer.GET).queryString("no",i).asEmpty();
        });

        assertEquals(10, MockServer.timesCalled);

        Unirest.get(MockServer.GET).queryString("no",0).asEmpty();

        assertEquals(11, MockServer.timesCalled);
    }

    @Test
    void canSetATTLOfACacheEntry() {
        Instant now = Instant.now();
        Clock.freeze(now);

        Unirest.config().cacheResponses(builder().maxAge(5, TimeUnit.MINUTES));

        Unirest.get(MockServer.GET).asEmpty();
        Unirest.get(MockServer.GET).asEmpty();

        assertEquals(1, MockServer.timesCalled);

        Clock.freeze(now.plus(10, ChronoUnit.MINUTES));

        Unirest.get(MockServer.GET).asEmpty();

        assertEquals(2, MockServer.timesCalled);
    }

    @Test
    void doesNotCacheByDefault_json() {
        HttpResponse<JsonNode> response1 = Unirest.get(MockServer.GET).queryString(of("a",1)).asJson();
        HttpResponse<JsonNode> response2 = Unirest.get(MockServer.GET).queryString(of("a",1)).asJson();

        assertNotEquals(
                response1.getBody().getObject().getString("requestId"),
                response2.getBody().getObject().getString("requestId")
        );
        assertEquals(2,  MockServer.timesCalled);
    }

    @Test
    void willCacheIfEnabled_json() {
        Unirest.config().cacheResponses(true);
        var response1 = Unirest.get(MockServer.GET).queryString(of("a",1)).asJson();
        var response2 = Unirest.get(MockServer.GET).queryString(of("a",1)).asJson();

        assertEquals(
                response1.getBody().getObject().getString("requestId"),
                response2.getBody().getObject().getString("requestId")
        );
        assertEquals(1,  MockServer.timesCalled);
    }

    @Test
    void retryAfterDoesNotReplayACachedRetryableResponse() {
        Unirest.config().cacheResponses(true).retryAfter(true, 3);
        MockServer.retryTimes(1, 429, 0.01);

        assertEquals(200, Unirest.get(MockServer.GET).asEmpty().getStatus());
        assertEquals(200, Unirest.get(MockServer.GET).asEmpty().getStatus());
        MockServer.assertRequestCount(2);
    }

    @Test
    void retryAfterDoesNotReplayACachedRetryableResponseAsync() throws Exception {
        Unirest.config().cacheResponses(true).retryAfter(true, 3);
        MockServer.retryTimes(1, 429, 0.01);

        assertEquals(200, Unirest.get(MockServer.GET).asEmptyAsync().get().getStatus());
        assertEquals(200, Unirest.get(MockServer.GET).asEmptyAsync().get().getStatus());
        MockServer.assertRequestCount(2);
    }

    @Test
    void differentGenericTypesDoNotShareACacheEntry() {
        Unirest.config().cacheResponses(true);

        var single = Unirest.get(MockServer.GET).asObject(new GenericType<Map<String, Object>>() {});
        var list = Unirest.get(MockServer.GET).asObject(new GenericType<List<String>>() {});

        assertNotSame(single, list);
        MockServer.assertRequestCount(2);
    }

    @Test
    void differentGenericTypesDoNotShareACacheEntryAsync() throws Exception {
        Unirest.config().cacheResponses(true);

        var single = Unirest.get(MockServer.GET).asObjectAsync(new GenericType<Map<String, Object>>() {}).get();
        var list = Unirest.get(MockServer.GET).asObjectAsync(new GenericType<List<String>>() {}).get();

        assertNotSame(single, list);
        MockServer.assertRequestCount(2);
    }

    @Test
    void differentGenericTypesDoNotShareACacheEntryWithAsyncCallback() throws Exception {
        Unirest.config().cacheResponses(true);

        var single = Unirest.get(MockServer.GET).asObjectAsync(new GenericType<Map<String, Object>>() {}, r -> {}).get();
        var list = Unirest.get(MockServer.GET).asObjectAsync(new GenericType<List<String>>() {}, r -> {}).get();

        assertNotSame(single, list);
        MockServer.assertRequestCount(2);
    }

    @Test
    void theSameGenericTypeIsStillCached() {
        Unirest.config().cacheResponses(true);
        var type = new GenericType<Map<String, Object>>() {};

        var first = Unirest.get(MockServer.GET).asObject(type);
        var second = Unirest.get(MockServer.GET).asObject(type);

        assertSame(first, second);
        MockServer.assertRequestCount(1);
    }

    @Test
    void differentResponseEncodingsDoNotShareACacheEntry() {
        Unirest.config().cacheResponses(true);

        Unirest.post(MockServer.CP1250).responseEncoding("UTF-8").asString();
        var response = Unirest.post(MockServer.CP1250).responseEncoding("windows-1250").asString();

        assertEquals("šžýáíé", response.getBody());
    }

    @Test
    void differentResponseEncodingsDoNotShareACacheEntryAsync() throws Exception {
        Unirest.config().cacheResponses(true);

        Unirest.post(MockServer.CP1250).responseEncoding("UTF-8").asStringAsync().get();
        var response = Unirest.post(MockServer.CP1250).responseEncoding("windows-1250").asStringAsync().get();

        assertEquals("šžýáíé", response.getBody());
    }

    @Test
    void differentObjectMappersDoNotShareACacheEntry() {
        Unirest.config().cacheResponses(true);

        Unirest.get(MockServer.GET).withObjectMapper(mapperReading("Ahab")).asObject(String.class);
        var response = Unirest.get(MockServer.GET).withObjectMapper(mapperReading("Ishmael")).asObject(String.class);

        assertEquals("Ishmael", response.getBody());
    }

    @Test
    void differentObjectMappersDoNotShareACacheEntryAsync() throws Exception {
        Unirest.config().cacheResponses(true);

        Unirest.get(MockServer.GET).withObjectMapper(mapperReading("Ahab")).asObjectAsync(String.class).get();
        var response = Unirest.get(MockServer.GET).withObjectMapper(mapperReading("Ishmael")).asObjectAsync(String.class).get();

        assertEquals("Ishmael", response.getBody());
    }

    private static ObjectMapper mapperReading(String name) {
        return new ObjectMapper() {
            @Override
            public <T> T readValue(String value, Class<T> valueType) {
                return valueType.cast(name);
            }

            @Override
            public String writeValue(Object value) {
                return name;
            }
        };
    }
}
