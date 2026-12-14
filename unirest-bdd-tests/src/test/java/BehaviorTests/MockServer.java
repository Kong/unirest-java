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

import com.google.common.base.Strings;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.Cookie;
import io.javalin.http.HttpStatus;
import io.javalin.websocket.WsConfig;
import jakarta.servlet.ServletOutputStream;
import org.eclipse.jetty.util.UrlEncoded;
import org.jetbrains.annotations.NotNull;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;


public class MockServer {


    public static int timesCalled;
    private static int pages = 1;
    private static int onPage = 1;
    private static int retryTimes = 0;
    private static int retryStatus = 429;
    private static String retrySeconds = "";
    private static final List<Pair<String, String>> responseHeaders = new ArrayList<>();
    private static final List<Cookie> cookies = new ArrayList<>();
    private static final WebSocketHandler ws = new WebSocketHandler();
    private static final JacksonObjectMapper om = new JacksonObjectMapper();
    private static String responseBody;
    public static final int PORT = 4567;
    public static final String HOST = "http://localhost:" + PORT;
    public static final String WEBSOCKET = "ws://localhost:" + PORT + "/websocket";
    public static final String SSE =  HOST + "/sse";
    public static final String WINDOWS_LATIN_1_FILE = HOST + "/public/data/cp1250.txt";
    public static final String REDIRECT = HOST + "/redirect";
    public static final String JAVALIN = HOST + "/sparkle/{spark}/yippy";
    public static final String BINARYFILE = HOST + "/binary";
    public static final String NOBODY = HOST + "/nobody";
    public static final String PAGED = HOST + "/paged";
    public static final String POST = HOST + "/post";
    public static final String GET = HOST + "/get";
    public static final String ERROR_RESPONSE = HOST + "/error";
    public static final String QUERY = HOST + "/query";
    public static final String DELETE = HOST + "/delete";
    public static final String GZIP = HOST + "/gzip";
    public static final String LATIN1 = HOST + "/latin1";
    public static final String CP1250 = HOST + "/cp1250";
    public static final String INVALID_CHARSET = HOST + "/invalid-charset";
    public static final String EMPTY_GZIP = HOST + "/empty-gzip";
    public static final String PATCH = HOST + "/patch";
    public static final String INVALID_REQUEST = HOST + "/invalid";
    public static final String PASSED_PATH_PARAM = GET + "/{params}/passed";
    public static final String PASSED_PATH_PARAM_MULTI = PASSED_PATH_PARAM + "/{another}";
    public static final String CHEESE = HOST + "/cheese";
    public static final String ALTGET = "http://127.0.0.1:" + PORT + "/get";
    public static final String ECHO_RAW = HOST + "/raw";
    public static final String TIMEOUT = HOST + "/timeout";
    public static final String STREAMING = HOST + "/streaming";
    public static final String BASICAUTH = HOST + "/basic";
    public static final String PROXYAUTH = HOST + "/proxy-auth";
    private static Javalin app;
    private static int errorCode = 400;
    private static RequestCapture lastRequest;
    private static volatile CountDownLatch streamingBodyRelease = new CountDownLatch(1);


    public static void setJsonAsResponse(Object o) {
        responseBody = om.writeValue(o);
    }

    public static void reset() {
        streamingBodyRelease.countDown();
        streamingBodyRelease = new CountDownLatch(1);
        responseBody = null;
        responseHeaders.clear();
        cookies.clear();
        pages = 1;
        onPage = 1;
        timesCalled = 0;
        WebSocketHandler.reset();
        retryTimes = 0;
        errorCode = 400;
        lastRequest = null;
    }

    static {
        app = Javalin.create(c -> {
            c.staticFiles.add("public/");
            c.routes.before(ctx -> {
                countCall();
                lastRequest = new RequestCapture(ctx);
            });
            c.routes.before("/basic", ctx -> {
                if (ctx.header("Authorization") == null) {
                    ctx.header("WWW-Authenticate", "Basic realm=\"User Visible Realm\", charset=\"UTF-8\"");
                    ctx.status(HttpStatus.UNAUTHORIZED);
                }
            });
            c.routes.before("/proxy-auth", ctx -> {
                if (ctx.header("Proxy-Authorization") == null) {
                    ctx.header("Proxy-Authenticate", "Basic realm=\"Proxy Realm\"");
                    ctx.status(HttpStatus.PROXY_AUTHENTICATION_REQUIRED);
                }
            });
            c.routes.ws("/websocket", ws);
            c.routes.sse("/sse", new TestSSEConsumer());
            c.routes.delete("/delete", MockServer::jsonResponse);
            c.routes.get("/sparkle/{spark}/yippy", MockServer::sparkle);
            c.routes.post("/post", MockServer::jsonResponse);
            c.routes.get("/get", MockServer::jsonResponse);
            c.routes.query("/query", MockServer::jsonResponse);
            c.routes.get("/gzip", MockServer::gzipResponse);
            c.routes.get("/latin1", MockServer::latin1Response);
            c.routes.post("/cp1250", MockServer::cp1250Response);
            c.routes.get("/invalid-charset", MockServer::invalidCharsetResponse);
            c.routes.post("/empty-gzip", MockServer::emptyGzipResponse);
            c.routes.get("/redirect", MockServer::redirect);
            c.routes.post("/redirect", MockServer::redirect);
            c.routes.patch("/patch", MockServer::jsonResponse);
            c.routes.get("/invalid", MockServer::inValid);
            c.routes.options("/get", MockServer::jsonResponse);
            c.routes.get("/nobody", MockServer::nobody);
            c.routes.head("/get", MockServer::jsonResponse);
            c.routes.put("/post", MockServer::jsonResponse);
            c.routes.get("/get/{params}/passed", MockServer::jsonResponse);
            c.routes.get("/get/{params}/passed/{another}", MockServer::jsonResponse);
            c.routes.get("/proxy", MockServer::proxiedResponse);
            c.routes.get("/binary", MockServer::file);
            c.routes.get("/paged", MockServer::paged);
            c.routes.post("/paged", MockServer::paged);
            c.routes.post("/raw", MockServer::echo);
            c.routes.get("/error", MockServer::error);
            c.routes.get("/hello", MockServer::helloWOrld);
            c.routes.get("/timeout", MockServer::timeout);
            c.routes.get("/streaming", MockServer::streaming);
            c.routes.get("/basic", MockServer::basic);
            c.routes.get("/proxy-auth", MockServer::proxyAuth);
            c.routes.error(404, MockServer::notFound);
        }).start(PORT);
        Runtime.getRuntime().addShutdownHook(new Thread(app::stop));
        try {
            new CountDownLatch(1).await(2, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    private static void basic(@NotNull Context context) {
        if (!(context.status().getCode() == 401)) {
            jsonResponse(context);
        }
    }

    private static void proxyAuth(@NotNull Context context) {
        if (!(context.status().getCode() == 407)) {
            jsonResponse(context);
        }
    }

    private static void timeout(Context context) {
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {

        }
        context.result("Hello World");
    }

    private static void streaming(Context context) throws Exception {
        var release = streamingBodyRelease;
        context.contentType("text/event-stream");
        var output = context.res().getOutputStream();
        output.write("data: a\n\n".getBytes(StandardCharsets.UTF_8));
        output.flush();
        if (!release.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Streaming response was not released");
        }
    }

    public static void releaseStreamingBody() {
        streamingBodyRelease.countDown();
    }


    private static void helloWOrld(Context c) {
         c.result("Hello World");
    }


    public static void main(String[] args){

    }

    private static void sparkle(Context request) {
        Map<String, String> sparks = new HashMap<>();
        sparks.put("contentType()", request.contentType());
        sparks.put("contextPath()", request.contextPath());
        sparks.put("host()", request.host());
        sparks.put("ip()", request.ip());
        sparks.put("pathInfo()", request.req().getPathInfo());
        sparks.put("port()", String.valueOf(request.port()));
        sparks.put("protocol()", request.protocol());
        sparks.put("scheme()", request.scheme());
        sparks.put("servletPath()", request.req().getServletPath());
        //sparks.put("requestMethod()", request.me());
        sparks.put("uri()", request.req().getRequestURI());
        sparks.put("url()", request.url());
        sparks.put("userAgent()", request.userAgent());
        sparks.put("queryString()", request.queryString());
        request.result(om.writeValue(sparks));
    }

    private static void error(Context request) {
        request.status(errorCode);
        request.result(Strings.nullToEmpty(responseBody));
    }

    private static void echo(Context request) {
        request.result(request.body());
    }

    private static void paged(Context context) {
        if (pages > onPage) {
            onPage++;
            context.header("nextPage", PAGED + "?page=" + onPage);
        }
        jsonResponse(context);
    }

    private static void notFound(Context context) {
        RequestCapture value = getRequestCapture(context);
        value.setStatus(404);
        context.status(404);
        context.result(om.writeValue(value));
    }

    private static Object file(Context context) throws Exception {
        File f = TestUtil.rezFile("/spidey.jpg");
        context.contentType("application/octet-stream");
        context.header("Content-Disposition", "attachment;filename=image.jpg");
        context.header("Content-Length", String.valueOf(f.length()));
        context.status(200);
        final ServletOutputStream out = context.res().getOutputStream();
        final FileInputStream in = new FileInputStream(f);
        in.transferTo(out);
        out.close();
        in.close();
        return null;
    }

    private static void nobody(Context request) {
        request.status(200);
    }

    private static void redirect(Context request) {
        request.redirect(GET, HttpStatus.MOVED_PERMANENTLY);
    }

    private static void inValid(Context request) {
        request.status(400);
        request.result("You did something bad");
    }

    private static Object emptyGzipResponse(Context response) throws Exception {
        response.res().setHeader("Content-Encoding", "gzip");
        response.res().setContentType("application/json");
        response.res().setStatus(200);
        response.res().getOutputStream().close();
        return null;
    }

    private static void latin1Response(Context context) {
        context.contentType("text/plain; charset=ISO-8859-1");
        context.result("caf\u00e9".getBytes(StandardCharsets.ISO_8859_1));
    }

    private static void cp1250Response(Context context) {
        context.contentType("text/plain");
        context.result("\u0161\u017e\u00fd\u00e1\u00ed\u00e9".getBytes(Charset.forName("windows-1250")));
    }

    private static void invalidCharsetResponse(Context context) throws Exception {
        String charset = context.queryParam("charset");
        String contentType = "text/plain; charset=" + (charset != null ? charset : "utf8mb4");
        String body = responseBody != null ? responseBody : "Call me Ishmael";
        context.res().setHeader("Content-Type", contentType);
        context.res().setStatus(200);
        context.res().getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
    }

    private static void gzipResponse(Context context) {
        context.header("Content-Encoding", "gzip");
        jsonResponse(context, true);
    }

    private static void proxiedResponse(Context context) {
         simpleResponse(context)
                .orElseGet(() -> {
                    RequestCapture value = getRequestCapture(context);
                    value.setIsProxied(true);
                    return om.writeValue(value);
                });
    }

    private static Optional<String> simpleResponse(Context context) {
        cookies.forEach(c -> context.cookie(c));
        responseHeaders.forEach(h -> context.res().addHeader(h.key, h.value));

        if (responseBody != null) {
            return Optional.of(responseBody);
        }
        return Optional.empty();
    }

    private static void jsonResponse(Context c){
        jsonResponse(c, false);
    }


    private static void jsonResponse(Context c, Boolean compress) {
        if(takeRetry()){
            if(retrySeconds != null) {
                c.header("Retry-After", retrySeconds);
            }
            c.status(retryStatus);
            return;
        }

         String content = simpleResponse(c)
                .orElseGet(() -> {
                    RequestCapture value = getRequestCapture(c);
                    return om.writeValue(value);
                });
         if(compress){
             c.result(zip(content));
         } else {
             c.res().setCharacterEncoding(StandardCharsets.UTF_8.name());
             c.result(content);
         }
    }

    private static byte[] zip(String content) {
        try {
            ByteArrayOutputStream obj = new ByteArrayOutputStream();
            GZIPOutputStream gzip = new GZIPOutputStream(obj);
            gzip.write(content.getBytes("UTF-8"));
            gzip.close();

            return obj.toByteArray();
        }catch (Exception e){
            throw new RuntimeException(e);
        }
    }

    private static RequestCapture getRequestCapture(Context context) {
        RequestCapture value = new RequestCapture(context);
        value.writeBody(context);
        return value;
    }

    public static void shutdown() {
        app.stop();
    }

    public static void setStringResponse(String stringResponse) {
        MockServer.responseBody = stringResponse;
    }

    public static void addResponseHeader(String key, String value) {
        responseHeaders.add(new Pair<>(key, value));
    }

    public static void expectedPages(int expected) {
        pages = expected;
    }

    public static void clearCookies() {
        cookies.clear();
    }

    public static void expectCookie(String name, String value) {
        cookies.add(new Cookie(name, UrlEncoded.encodeString(value)));
    }

    public static void expectCookie(Cookie cookie) {
        cookies.add(cookie);
    }

    public static void clearHeaders() {
        responseHeaders.clear();
    }

    public static RequestCapture lastRequest() {
        return lastRequest;
    }

    public static class WebSocketHandler implements Consumer<WsConfig> {

        private static String onOpenMessage = "Open";
        private WsConfig handler;
        public static Map<String, String> headers = new HashMap<>();

        public static void reset() {
            headers.clear();
            onOpenMessage = "Open";
        }

        public static void expectOpeningMessage(String message) {
            onOpenMessage = message;
        }

        @Override
        public void accept(WsConfig wsHandler) {
            this.handler = wsHandler;
            this.handler.onMessage(c -> {
                c.send("thank you");
            });
            this.handler.onConnect(c -> {
                headers = c.headerMap();
                c.send(onOpenMessage);
            });
        }
    }

    // synchronized: concurrent requests reach the server on different threads
    private static synchronized void countCall() {
        timesCalled++;
    }

    private static synchronized boolean takeRetry() {
        if (retryTimes > 0) {
            retryTimes--;
            return true;
        }
        return false;
    }

    public static void retryTimes(int numberOfTimeToFail, int status, Double seconds){
        retryTimes(numberOfTimeToFail, status, String.valueOf(seconds));
    }

    public static void retryTimes(int numberOfTimeToFail, int status, String seconds) {
        retryTimes = numberOfTimeToFail;
        retryStatus = status;
        retrySeconds = seconds;
    }

    public static void assertRequestCount(int i) {
        assertEquals(i, timesCalled);
    }

    public static void expectErrorCode(int i) {
        errorCode = i;
    }

    public static final class Sse {
        public static void sendComment(String comment) {
            TestSSEConsumer.sendComment(comment);
        }

        public static void sendEvent(String content) {
            TestSSEConsumer.sendEvent(content);
        }

        public static void sendEvent(String id, String event, String content) {
           TestSSEConsumer.sendEvent(id, event, content);
        }

        public static void sendEvent(String event, String content) {
            TestSSEConsumer.sendEvent(event, content);
        }

        public static void queueEvent(String id, String event, String content) {
            TestSSEConsumer.queueEvent(id, event, content);
        }

        public static RequestCapture lastRequest() {
            return TestSSEConsumer.getLastRequest();
        }

        public static void keepAlive(boolean value) {
             TestSSEConsumer.keepAlive(value);
        }
    }
}
