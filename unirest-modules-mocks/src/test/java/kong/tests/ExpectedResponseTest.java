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

package kong.tests;

import kong.unirest.core.*;
import kong.unirest.core.json.JSONObject;
import kong.unirest.modules.gson.GsonObjectMapper;
import org.junit.jupiter.api.Test;

import static kong.unirest.core.HttpMethod.GET;
import static kong.unirest.core.HttpStatus.BAD_REQUEST;
import static net.javacrumbs.jsonunit.assertj.JsonAssertions.assertThatJson;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ExpectedResponseTest extends Base {

    @Test
    void getRequestSummaryOnResponse() {
        client.expect(GET, "http://localhost/get/cheese/passed")
                .queryString("params", "cheese")
                .thenReturn();

        HttpRequestSummary sum = Unirest.get("http://localhost/get/{params}/passed")
                .routeParam("params", "cheese")
                .queryString("fruit", "apples")
                .asEmpty()
                .getRequestSummary();

        assertEquals("http://localhost/get/cheese/passed?fruit=apples", sum.getUrl());
        assertEquals("http://localhost/get/{params}/passed", sum.getRawPath());
        assertEquals(HttpMethod.GET, sum.getHttpMethod());
    }

    @Test
    void trailingValuelessQueryParamInTheExpectedPathIsRequired() {
        var expected = client.expect(GET, path + "?a=1&flag");
        expected.thenReturn();

        Unirest.get(path + "?a=1").asEmpty();
        expected.verify(Times.never());

        Unirest.get(path + "?a=1&flag").asEmpty();
        expected.verify(Times.exactly(1));
    }

    @Test
    void canExpectErrors() {
        client.expect(HttpMethod.GET, path).thenReturn().withStatus(BAD_REQUEST, "oh noes");

        HttpResponse<String> response = Unirest.get(path).asString();

        assertEquals(BAD_REQUEST, response.getStatus());
        assertEquals("oh noes", response.getStatusText());
    }

    @Test
    void canExpectErrorsJustStatus() {
        client.expect(HttpMethod.GET, path).thenReturn().withStatus(BAD_REQUEST);

        HttpResponse<String> response = Unirest.get(path).asString();

        assertEquals(BAD_REQUEST, response.getStatus());
        assertEquals("", response.getStatusText());
    }

    @Test
    void simpleGetString() {
        client.expect(HttpMethod.GET, path)
                .thenReturn("Hello World");

        assertEquals("Hello World", Unirest.get(path).asString().getBody());
    }

    @Test
    void simpleGetBytes() {
        client.expect(HttpMethod.GET, path)
                .thenReturn("Hello World");

        byte[] body = Unirest.get(path).asBytes().getBody();
        assertEquals("Hello World", new String(body));
    }

    @Test
    void simpleJson() {
        client.expect(HttpMethod.GET, path)
                .thenReturn("{\"fruit\": \"apple\"}");

        assertEquals("apple",
                Unirest.get(path).asJson().getBody().getObject().getString("fruit"));
    }

    @Test
    void setReturnAsJson() {
        client.expect(HttpMethod.GET, path)
                .thenReturn(new JSONObject("{\"fruit\": \"apple\"}"));

        assertEquals("apple",
                Unirest.get(path).asJson().getBody().getObject().getString("fruit"));
    }

    @Test
    void canPassInAndReturnObjectsAsJson() {
        client.expect(HttpMethod.GET, path)
                .thenReturn(new Pojo("apple"));

        Pojo pojo = Unirest.get(path).asObject(Pojo.class).getBody();
        assertEquals("apple", pojo.fruit);
    }

    @Test
    void willUseRequestObjectMapperIfSupplied() {
        client.expect(HttpMethod.GET, path)
                .thenReturn(new Pojo("apple"));

        String pojo = Unirest.get(path)
                .withObjectMapper(new DerpMapper())
                .asString()
                .getBody();

        assertEquals("derp", pojo);
    }

    @Test
    void willUseConfigObjectMapperIfSupplied() {
        client.expect(HttpMethod.GET, path)
                .thenReturn(new Pojo("apple"));

        Unirest.config().setObjectMapper(new DerpMapper());

        String pojo = Unirest.get(path)
                .asString()
                .getBody();

        assertEquals("derp", pojo);
    }

    @Test
    void canSerializeTheBodyOfAMockResponse() {
        client.expect(GET, path)
                .thenReturn(MockResponse.ok(new Pojo("breadfruit")).serializeBodyWith(new GsonObjectMapper()));

        var pojo = Unirest.get(path).asObject(Pojo.class).getBody();

        assertEquals("breadfruit", pojo.fruit);
    }

    @Test
    void mockResponseDoesNotUseTheObjectMapperOfTheRequest() {
        client.expect(GET, path)
                .thenReturn(MockResponse.ok(new Pojo("breadfruit")).serializeBodyWith(new GsonObjectMapper()));

        var body = Unirest.get(path)
                .withObjectMapper(new DerpMapper())
                .asString()
                .getBody();

        assertEquals("{\"fruit\":\"breadfruit\"}", body);
    }

    @Test
    void mockResponseUsesTheToStringOfTheBodyByDefault() {
        var body = new Object() {
            @Override
            public String toString() {
                return "Call me Ishmael";
            }
        };
        client.expect(GET, path)
                .thenReturn(MockResponse.ok(body));

        assertEquals("Call me Ishmael", Unirest.get(path).asString().getBody());
    }

    @Test
    void canSetResponseHeaders() {
        client.expect(GET, path)
                .thenReturn("foo")
                .withHeader("monster", "grover");

        HttpResponse<String> rez = Unirest.get(path).asString();
        assertEquals("foo", rez.getBody());
        assertEquals("grover", rez.getHeaders().getFirst("monster"));
    }

    @Test
    void canReturnEmptyWithHeaders() {
        client.expect(GET, path)
                .thenReturn()
                .withHeader("monster", "grover");

        HttpResponse<String> rez = Unirest.get(path).asString();
        assertNull(rez.getBody());
        assertEquals("grover", rez.getHeaders().getFirst("monster"));
    }

    @Test
    void justStrings(){
        client.expect(GET, path)
                .thenReturn(MockResponse.ok("Hi Mom"));

        var result = Unirest.get(path).asString();
        assertEquals("Hi Mom", result.getBody());
    }

    @Test
    void usesTheToStringOfThebject(){
        client.expect(GET, path)
                .thenReturn(MockResponse.ok(new Object(){
                    @Override
                    public String toString(){
                        return "Hi Mom";
                    }
                }));

        var result = Unirest.get(path).asString();
        assertEquals("Hi Mom", result.getBody());
    }

    @Test
    void usingJsonNodes(){
        client.expect(GET, path)
                .thenReturn(new JSONObject("{\"fruit\": \"apple\"}"));

        var result = Unirest.get(path).asJson();
        assertThatJson(result.getBody().toString())
                .isEqualTo("{\"fruit\": \"apple\"}");
    }

    private class DerpMapper implements ObjectMapper {
        @Override
        public <T> T readValue(String value, Class<T> valueType) {
            return (T)value;
        }

        @Override
        public String writeValue(Object value) {
            return "derp";
        }
    }
}
