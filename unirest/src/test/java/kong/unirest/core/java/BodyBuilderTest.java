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

package kong.unirest.core.java;

import kong.unirest.core.MultiPartBuilder;
import kong.unirest.core.MultipartBody;
import kong.unirest.core.MultipartMode;
import kong.unirest.core.Unirest;
import kong.unirest.core.UnirestInstance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.http.HttpRequest;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BodyBuilderTest {

    @ParameterizedTest
    @CsvSource({
            "plain, plain",
            "a&b, a%26b",
            "a=b, a%3Db",
            "a+b, a%2Bb",
            "a%b, a%25b",
            "first name, first+name",
            "café, caf%C3%A9",
            "日本語, %E6%97%A5%E6%9C%AC%E8%AA%9E",
            "a%26b, a%2526b"
    })
    void encodesFormFieldNamesAndValues(String name, String encodedName) throws Exception {
        try (UnirestInstance client = Unirest.spawnInstance()) {
            MultipartBody request = client.post("http://localhost/form").field(name, "v +&=%");

            assertEquals(encodedName + "=v+%2B%26%3D%25", body(request));
        }
    }

    @Test
    void usesTheFormCharsetForNamesAndValues() throws Exception {
        try (UnirestInstance client = Unirest.spawnInstance()) {
            MultipartBody request = client.post("http://localhost/form")
                    .charset(StandardCharsets.ISO_8859_1)
                    .field("café+", "thé +");

            assertEquals("caf%E9%2B=th%E9+%2B", body(request));
        }
    }

    @Test
    void defaultsToUtf8WhenCharsetIsOmitted() throws Exception {
        try (UnirestInstance client = Unirest.spawnInstance()) {
            MultipartBody request = client.post("http://localhost/form")
                    .noCharset()
                    .field("café+", "thé +");

            assertEquals("caf%C3%A9%2B=th%C3%A9+%2B", body(request));
            assertEquals("application/x-www-form-urlencoded", request.getHeaders().getFirst("Content-Type"));
        }
    }

    @Test
    void preservesRepeatedFieldNames() throws Exception {
        try (UnirestInstance client = Unirest.spawnInstance()) {
            MultipartBody request = client.post("http://localhost/form")
                    .field("a&b", "one")
                    .field("a&b", "two");

            assertEquals("a%26b=one&a%26b=two", body(request));
        }
    }

    @Test
    void encodesLineBreaksInMultipartNamesAndFilenames() throws Exception {
        try (UnirestInstance client = Unirest.spawnInstance()) {
            MultipartBody request = client.post("http://localhost/upload")
                    .field("file\r\nX-Injected: name", new ByteArrayInputStream("data".getBytes(StandardCharsets.UTF_8)), "a.txt\r\nContent-Type: text/html\r\n\r\n<script>")
                    .boundary("b");

            assertEquals("--b\r\n"
                    + "Content-Disposition: form-data; name=\"file%0D%0AX-Injected: name\"; filename=\"a.txt%0D%0AContent-Type: text/html%0D%0A%0D%0A<script>\"\r\n"
                    + "Content-Type: application/octet-stream\r\n"
                    + "\r\n"
                    + "data\r\n"
                    + "--b--\r\n", body(request));
        }
    }

    @ParameterizedTest
    @EnumSource(MultipartMode.class)
    void sendsAByteArrayPartWithoutAFileName(MultipartMode mode) throws Exception {
        try (UnirestInstance client = Unirest.spawnInstance()) {
            MultipartBody request = client.post("http://localhost/upload")
                    .multiPartContent()
                    .field("content", "data".getBytes(StandardCharsets.UTF_8), (String) null)
                    .mode(mode)
                    .boundary("b");

            assertEquals("--b\r\n"
                    + "Content-Disposition: form-data; name=\"content\"\r\n"
                    + "Content-Type: application/octet-stream\r\n"
                    + "\r\n"
                    + "data\r\n"
                    + "--b--\r\n", body(request));
        }
    }

    @Test
    void sendsAFilePartWithCustomFileName(@TempDir Path tempDir) throws Exception {
        var file = tempDir.resolve("pequod.txt");
        Files.writeString(file, "Call me Ishmael", StandardCharsets.UTF_8);

        try (var client = Unirest.spawnInstance()) {
            var request = client.post("http://localhost/upload")
                    .field(MultiPartBuilder.named("log")
                            .value(file.toFile())
                            .fileName("moby-dick.txt")
                            .contentType("text/plain"))
                    .boundary("b");

            assertEquals("--b\r\n"
                    + "Content-Disposition: form-data; name=\"log\"; filename=\"moby-dick.txt\"\r\n"
                    + "Content-Type: text/plain\r\n"
                    + "\r\n"
                    + "Call me Ishmael\r\n"
                    + "--b--\r\n", body(request));
        }
    }

    @Test
    void sendsAFilePartWithDefaultFileNameWhenOmitted(@TempDir Path tempDir) throws Exception {
        var file = tempDir.resolve("pequod.txt");
        Files.writeString(file, "Call me Ishmael", StandardCharsets.UTF_8);

        try (var client = Unirest.spawnInstance()) {
            var request = client.post("http://localhost/upload")
                    .field(MultiPartBuilder.named("log")
                            .value(file.toFile())
                            .contentType("text/plain"))
                    .boundary("b");

            assertEquals("--b\r\n"
                    + "Content-Disposition: form-data; name=\"log\"; filename=\"pequod.txt\"\r\n"
                    + "Content-Type: text/plain\r\n"
                    + "\r\n"
                    + "Call me Ishmael\r\n"
                    + "--b--\r\n", body(request));
        }
    }

    @Test
    void standardizesFilePartCustomFileNameInStrictMode(@TempDir Path tempDir) throws Exception {
        var file = tempDir.resolve("pequod.txt");
        Files.writeString(file, "Call me Ishmael", StandardCharsets.UTF_8);

        try (var client = Unirest.spawnInstance()) {
            var request = client.post("http://localhost/upload")
                    .field(MultiPartBuilder.named("log")
                            .value(file.toFile())
                            .fileName("moby-äöü.txt")
                            .contentType("text/plain"))
                    .mode(MultipartMode.STRICT)
                    .boundary("b");

            assertEquals("--b\r\n"
                    + "Content-Disposition: form-data; name=\"log\"; filename=\"moby-???.txt\"\r\n"
                    + "Content-Type: text/plain\r\n"
                    + "\r\n"
                    + "Call me Ishmael\r\n"
                    + "--b--\r\n", body(request));
        }
    }

    @Test
    void theMultipartContentTypeReplacesOneTheRequestAlreadyHas() {
        try (UnirestInstance client = Unirest.spawnInstance()) {
            client.config().setDefaultHeader("Content-Type", "application/json");
            MultipartBody request = client.post("http://localhost/upload")
                    .field("file", new ByteArrayInputStream("data".getBytes(StandardCharsets.UTF_8)), "a.txt")
                    .boundary("b");

            new BodyBuilder(request).getBody();

            assertEquals(List.of("multipart/form-data; boundary=b;charset=UTF-8"),
                    request.getHeaders().get("Content-Type"));
        }
    }

    @Test
    void sendingTheSameMultipartRequestAgainDoesNotAddAnotherContentType() {
        try (UnirestInstance client = Unirest.spawnInstance()) {
            MultipartBody request = client.post("http://localhost/upload")
                    .field("file", new ByteArrayInputStream("data".getBytes(StandardCharsets.UTF_8)), "a.txt")
                    .boundary("b");

            new BodyBuilder(request).getBody();
            new BodyBuilder(request).getBody();

            assertEquals(List.of("multipart/form-data; boundary=b;charset=UTF-8"),
                    request.getHeaders().get("Content-Type"));
        }
    }

    private String body(MultipartBody request) throws Exception {
        HttpRequest.BodyPublisher publisher = new BodyBuilder(request).getBody();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        CompletableFuture<String> result = new CompletableFuture<>();
        publisher.subscribe(new Flow.Subscriber<ByteBuffer>() {
            @Override
            public void onSubscribe(Flow.Subscription subscription) {
                subscription.request(Long.MAX_VALUE);
            }

            @Override
            public void onNext(ByteBuffer item) {
                byte[] chunk = new byte[item.remaining()];
                item.get(chunk);
                bytes.write(chunk, 0, chunk.length);
            }

            @Override
            public void onError(Throwable error) {
                result.completeExceptionally(error);
            }

            @Override
            public void onComplete() {
                result.complete(bytes.toString(StandardCharsets.UTF_8));
            }
        });
        return result.get(5, TimeUnit.SECONDS);
    }
}
