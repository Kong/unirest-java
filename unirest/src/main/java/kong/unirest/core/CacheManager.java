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

import java.io.File;
import java.math.BigInteger;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

class CacheManager {

    private final CacheWrapper wrapper = new CacheWrapper();
    private final CacheWrapper asyncWrapper = new CacheWrapper();
    private final Cache backingCache;

    private Client originalClient;

    /**
     * Result type for requests whose outcome depends on caller supplied code (a Function or Consumer).
     * The class alone cannot tell two such callbacks apart, so these requests bypass the cache.
     */
    static final class Uncacheable {
        private Uncacheable() {
        }
    }

    public CacheManager() {
        this(100, 0);
    }

    public CacheManager(int depth, long ttl) {
        this(new CacheMap(depth, ttl));
    }

    public CacheManager(Cache backing) {
        backingCache = backing;
    }

    // Responses the retry strategy would retry must not be replayed from the cache
    void setRetryStrategy(RetryStrategy strategy) {
        if (backingCache instanceof CacheMap) {
            ((CacheMap) backingCache).retryStrategy = strategy;
        }
    }

    Client wrap(Client client) {
        this.originalClient = client;
        return wrapper;
    }

    Client wrapAsync(Client client) {
        this.originalClient = client;
        return asyncWrapper;
    }

    public class CacheWrapper implements Client {

        @Override
        public Object getClient() {
            return originalClient.getClient();
        }

        @Override
        public <T> HttpResponse<T> request(HttpRequest request,
                                           Function<RawResponse, HttpResponse<T>> transformer,
                                           Class<?> responseType) {
            if (responseType == Uncacheable.class) {
                return originalClient.request(request, transformer, Object.class);
            }
            if (writesToDisk(responseType)) {
                return originalClient.request(request, transformer, responseType);
            }
            return backingCache.get(request, responseType,
                    () -> originalClient.request(request, transformer, responseType));
        }

        @Override
        public <T> CompletableFuture<HttpResponse<T>> request(HttpRequest request,
                                                              Function<RawResponse, HttpResponse<T>> transformer,
                                                              CompletableFuture<HttpResponse<T>> callback,
                                                              Class<?> responseType) {
            if (responseType == Uncacheable.class) {
                return originalClient.request(request, transformer, callback, Object.class);
            }
            if (writesToDisk(responseType)) {
                return originalClient.request(request, transformer, callback, responseType);
            }
            CompletableFuture<HttpResponse<T>> response = backingCache.getAsync(request, responseType,
                    () -> originalClient.request(request, transformer, callback, responseType));
            // A cached future belongs to an earlier request, so this callback still needs its result
            if (callback != null && response != callback) {
                response.whenComplete((value, error) -> {
                    if (error != null) {
                        callback.completeExceptionally(error);
                    } else {
                        callback.complete(value);
                    }
                });
            }
            return response;
        }

        // asFile writes the file while transforming the response, which a cache hit skips
        private boolean writesToDisk(Class<?> responseType) {
            return File.class.equals(responseType);
        }

        @Override //
        public WebSocketResponse websocket(WebSocketRequest request, WebSocket.Listener listener) {
            return originalClient.websocket(request, listener);
        }

        @Override
        public CompletableFuture<Void> sse(SseRequest request, SseHandler handler) {
            return originalClient.sse(request, handler);
        }

        @Override
        public Stream<Event> sse(SseRequest request) {
            return originalClient.sse(request);
        }
    }

    /**
     * A functional interface to generate a cache key
     */
    @FunctionalInterface
    interface KeyGenerator {
        /**
         * A function to generate a cache key
         * @param request the current http request
         * @param isAsync indicates if this request is being executed async
         * @param responseType the response type (String, JsonNode, etc)
         * @return a key which can be used as a hash for the cache
         */
        Key apply(HttpRequest request, Boolean isAsync, Class<?> responseType);
    }

    /**
     * Interface for the cache key which can be implemented by consumers
     * The key should implement equals and hashCode
     * It must return the time the key was created.
     */
    interface Key {
        /**
         * @param   obj   the reference object with which to compare.
         * @return  {@code true} if this object is the same as the obj
         *          argument; {@code false} otherwise.
         * @see     #hashCode()
         * @see     java.util.HashMap
         */
        @Override
        boolean equals(Object obj);

        /**
         * As much as is reasonably practical, the hashCode method defined
         * by class {@code Object} does return distinct integers for
         * distinct objects. (The hashCode may or may not be implemented
         * as some function of an object's memory address at some point
         * in time.)
         *
         * @return  a hash code value for this object.
         * @see     java.lang.Object#equals(java.lang.Object)
         * @see     java.lang.System#identityHashCode
         */
        @Override
        int hashCode();

        /**
         * The time the key was created to be used by purging functions
         * @return the time as an instant
         */
        Instant getTime();
    }

    static class CacheMap extends LinkedHashMap<Key, Object> implements Cache {
        private final int maxSize;
        private long ttl;
        private KeyGenerator keyGen = HashKey::new;
        private volatile RetryStrategy retryStrategy;

        CacheMap(int maxSize, long ttl) {
            this.maxSize = maxSize;
            this.ttl = ttl;
        }

        @Override
        public <T> HttpResponse<T> get(HttpRequest request, Class<?> responseType, Supplier<HttpResponse<T>> fetcher) {
            var key = keyGen.apply(request, false, responseType);
            return (HttpResponse<T>) getOrFetch(key, fetcher);
        }

        @Override
        public <T> CompletableFuture getAsync(HttpRequest request, Class<?> responseType, Supplier<CompletableFuture<HttpResponse<T>>> fetcher) {
            var key = keyGen.apply(request, true, responseType);
            var future = (CompletableFuture<?>) getOrFetch(key, fetcher);
            if (future != null) {
                future.whenComplete((response, error) -> {
                    if (error != null) {
                        evict(key, future);
                    }
                });
            }
            return future;
        }

        // Like a sync request that throws, a failed async request must not stay in the cache
        private synchronized void evict(Key key, Object value) {
            super.remove(key, value);
        }

        // The fetcher runs the request, so it must not run while holding the lock or inside
        // computeIfAbsent: other threads would block on it, and HashMap throws
        // ConcurrentModificationException when the map changes during the mapping function.
        private Object getOrFetch(Key key, Supplier<?> fetcher) {
            synchronized (this) {
                clearOld();
                Object cached = super.get(key);
                if (cached != null) {
                    if (!isFailedFuture(cached) && !isRetryable(cached)) {
                        return cached;
                    }
                    super.remove(key);
                }
            }
            Object fetched = fetcher.get();
            if (fetched == null) {
                return null;
            }
            synchronized (this) {
                Object cached = super.putIfAbsent(key, fetched);
                return cached == null ? fetched : cached;
            }
        }

        private boolean isFailedFuture(Object cached) {
            return cached instanceof CompletableFuture && ((CompletableFuture<?>) cached).isCompletedExceptionally();
        }

        // A request still in flight stays shared; it is checked once it has a response.
        private boolean isRetryable(Object cached) {
            RetryStrategy strategy = retryStrategy;
            if (strategy == null) {
                return false;
            }
            if (cached instanceof CompletableFuture) {
                var future = (CompletableFuture<?>) cached;
                if (!future.isDone() || future.isCompletedExceptionally()) {
                    return false;
                }
                cached = future.join();
            }
            return strategy.isRetryable((HttpResponse<?>) cached);
        }

        private void clearOld() {
            if (ttl > 0) {
                Instant now = Util.now();
                keySet().removeIf(k -> ChronoUnit.MILLIS.between(k.getTime(), now) > ttl);
            }
        }

        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Object> eldest) {
            return size() > maxSize;
        }

        static class HashKey implements Key  {
            private final BigInteger hash;
            private final Instant time;
            private final ObjectMapper objectMapper;

            HashKey(HttpRequest request, Boolean isAsync, Class<?> responseType) {
                try {
                    this.time = request.getCreationTime();

                    var sha = new Hash(MessageDigest.getInstance("SHA-256"));
                    sha.update(request.getHttpMethod());
                    sha.update(request.getUrl());
                    request.getHeaders().all().stream()
                            .map(h -> h.getName() + ": " + h.getValue())
                            .forEach(sha::update);
                    sha.update(isAsync);
                    sha.update(responseType);
                    request.getBody().ifPresent(b -> sha.updateBody((Body) b));
                    if (request instanceof BaseRequest) {
                        var base = (BaseRequest<?>) request;
                        sha.update(base.getResponseEncoding());
                        this.objectMapper = base.getRequestObjectMapper().orElse(null);
                    } else {
                        this.objectMapper = null;
                    }
                    this.hash = sha.getDigest();
                } catch (Exception e) {
                    throw new UnirestException(e);
                }
            }

            private static class Hash {
                private final MessageDigest md;

                Hash(MessageDigest md){
                    this.md = md;
                }

                void update(Object thing) {
                    update(String.valueOf(thing).getBytes(StandardCharsets.UTF_8));
                }

                // Length-prefixed so a value containing a separator can't be read as two values.
                void update(byte[] bytes) {
                    md.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
                    md.update(bytes);
                }

                void updateBody(Body body) {
                    update(body.isEntityBody());
                    update(body.isMultiPart());
                    update(body.getCharset());
                    if (body.isEntityBody()) {
                        updatePart(body.uniPart());
                    } else {
                        update(body.getMode());
                        body.multiParts().forEach(this::updatePart);
                    }
                }

                private void updatePart(BodyPart part) {
                    update(part.getName());
                    update(part.getFileName());
                    update(part.getContentType());
                    List<Header> headers = part.getHeaders() == null ? List.of() : part.getHeaders().all();
                    update(headers.size());
                    headers.forEach(h -> {
                        update(h.getName());
                        update(h.getValue());
                    });
                    Object value = part.getValue();
                    if (value instanceof byte[]) {
                        update((byte[]) value);
                    } else if (value instanceof String) {
                        update(value);
                    } else {
                        // Files and streams are only read when the request is sent, so they can't be
                        // compared here and never share an entry.
                        update(UUID.randomUUID());
                    }
                }

                BigInteger getDigest(){
                    return new BigInteger(1, md.digest());
                }

            }

            @Override
            public boolean equals(Object o) {
                if (this == o) {
                    return true;
                }
                if (o == null || getClass() != o.getClass()) {
                    return false;
                }
                HashKey key = (HashKey) o;
                return hash.equals(key.hash) && Objects.equals(objectMapper, key.objectMapper);
            }

            @Override
            public int hashCode() {
                return hash.hashCode();
            }

            @Override
            public Instant getTime() {
                return time;
            }
        }
    }
}
