
# Caching
Unirest offers a simple im memory response caching mechanism with a few options for entry expiration.
This can be either be enabled with defaults, with expiration options or consumers may supply a custom cache backed by the cache of their choice.
It is recommended that in high load systems consumers back the cache with a dedicated cache implementation like EHCache or Guava.

#### Basic cache:
```java
     Unirest.config().cacheResponses(true);

     //These 1st response will be cached in this case:
     Unirest.get("https://somwhere").asString();
     Unirest.get("https://somwhere").asString();
```
Requests are matched on their method, URL, headers, body, response type, `responseEncoding` and `withObjectMapper`. Reuse the same `ObjectMapper` instance when you set one on a request, otherwise each new instance gets its own entry. Requests that upload a File or InputStream are never answered from the cache because their content is only read when the request is sent.

`asObject(Function)`, `asObjectAsync(Function)`, `thenConsume` and `thenConsumeAsync` are never cached. These requests are always sent to the server so that your function or consumer runs every time.

Server-Sent Events (SSE) are never cached. SSE requests are always sent to the server, even when caching is enabled.

File downloads (`asFile`, `asFileAsync` and `asObject(File.class)`) are never cached. These requests are always sent to the server so that the file is written every time.

#### Advanced Options:
You can use a builder to customize eviction rules:

```java
   Unirest.config().cacheResponses(builder()
               .depth(5) // Depth is the max number of entries cached
               .maxAge(5, TimeUnit.MINUTES)); // Max age is how long the entry will be kept.
```

#### Custom Caches
You can also supply a custom cache by implementing the Cache Interface
```java
    public static void main(String[] args){
       Unirest.config().cacheResponses(Cache.builder().backingCache(new GuavaCache()));
    }

    // Example backing cache using Guava
    public static class GuavaCache implements Cache {
            com.google.common.cache.Cache<Key, HttpResponse> regular = CacheBuilder.newBuilder().build();
            com.google.common.cache.Cache<Key, CompletableFuture> async = CacheBuilder.newBuilder().build();
            @Override
            public <T> HttpResponse get(Key key, Supplier<HttpResponse<T>> fetcher) {
                try {
                    return regular.get(key, fetcher::get);
                } catch (ExecutionException e) {
                    throw new RuntimeException(e);
                }
            }
    
            @Override
            public <T> CompletableFuture getAsync(Key key, Supplier<CompletableFuture<HttpResponse<T>>> fetcher) {
                try {
                    return async.get(key, fetcher::get);
                } catch (ExecutionException e) {
                    throw new RuntimeException(e);
                }
            }
        }

```