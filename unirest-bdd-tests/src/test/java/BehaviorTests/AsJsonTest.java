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

import kong.unirest.core.*;
import kong.unirest.core.json.JSONObject;
import kong.unirest.core.json.JSONPointerException;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

class AsJsonTest extends BddTest {

    @Test
    void whenNoBodyIsReturned() {
        var i = Unirest.get(MockServer.NOBODY).asJson();

        assertEquals(HttpStatus.OK, i.getStatus());
        assertEquals("{}", i.getBody().toString());
    }

    @Test
    void toStringAObject() {
        MockServer.setStringResponse(new JSONObject().put("f", 1).put("a", Arrays.asList(2, 3, 4)).toString());
        var i = Unirest.get(MockServer.GET).asJson();

        assertEquals("{\"f\":1,\"a\":[2,3,4]}", i.getBody().toString());
    }

    @Test
    void getNumberFromAResponseKeepsTheSizeOfTheNumber() {
        MockServer.setStringResponse("{\"big\":4294967296,\"decimal\":1.5}");
        var body = Unirest.get(MockServer.GET).asJson().getBody().getObject();

        assertEquals(4294967296L, body.getNumber("big"));
        assertEquals(1.5d, body.getNumber("decimal"));
    }

    @Test
    void toPrettyStringAObject() {
        MockServer.setStringResponse(new JSONObject().put("f", 1).put("a", Arrays.asList(2, 3, 4)).toString());
        var i = Unirest.get(MockServer.GET).asJson();

        assertEquals("{\n" +
                "  \"f\": 1,\n" +
                "  \"a\": [\n" +
                "    2,\n" +
                "    3,\n" +
                "    4\n" +
                "  ]\n" +
                "}", i.getBody().toPrettyString());
    }

    @Test
    void canGetBinaryResponse() {
        var i = Unirest.get(MockServer.GET)
                .queryString("foo", "bar")
                .asJson();

        assertJson(i);
    }

    @Test
    void canGetBinaryResponseAsync() throws Exception {
        var r = Unirest.get(MockServer.GET)
                .queryString("foo", "bar")
                .asJsonAsync();

        assertJson(r.get());
    }

    @Test
    void canGetBinaryResponseAsyncWithCallback() {
        Unirest.get(MockServer.GET)
                .queryString("foo", "bar")
                .asJsonAsync(r -> {
                    assertJson(r);
                    asyncSuccess();
                });

        assertAsync();
    }

    @Test
    void failureToReturnValidJsonWillResultInAnEmptyNode() {
        var response = Unirest.get(MockServer.INVALID_REQUEST).asJson();

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatus());
        assertNull(response.getBody());
        assertTrue(response.getParsingError().isPresent());

        var ex = response.getParsingError().get();
        assertEquals("You did something bad", ex.getOriginalBody());
        assertEquals("kong.unirest.core.json.JSONException: Invalid JSON",
                response.getParsingError().get().getMessage());

    }

    @Test
    void failureToReturnValidJsonWillResultInAnEmptyNodeAsync() {
        Unirest.get(MockServer.INVALID_REQUEST)
                .asJsonAsync(new MockCallback<>(this, response -> {
                    assertEquals(HttpStatus.BAD_REQUEST, response.getStatus());
                    assertNull(response.getBody());
                    assertTrue(response.getParsingError().isPresent());
                    assertEquals("kong.unirest.core.json.JSONException: Invalid JSON",
                            response.getParsingError().get().getMessage());

                }));

        assertAsync();
    }

    @Test
    void doNotEscapeHTML() {
        MockServer.setStringResponse("{\"test\":\"it's a && b || c + 1!?\"}");

        var test = Unirest.get(MockServer.GET)
                .asJson()
                .getBody()
                .getObject();

        assertEquals("{\"test\":\"it's a && b || c + 1!?\"}", test.toString());
    }

    @Test
    void queryResponseWithUriFragmentJsonPointer() {
        MockServer.setStringResponse("{\"foo\":[\"bar\",\"baz\"],\"e^f\":5,\"a b\":7}");

        var body = Unirest.get(MockServer.GET)
                .asJson()
                .getBody()
                .getObject();

        assertEquals(body.toString(), body.query("#").toString());
        assertEquals("bar", body.query("#/foo/0"));
        assertEquals(5, body.query("#/e%5Ef"));
        assertEquals(7, body.query("#/a%20b"));
    }

    @Test
    void queryResponseWithLiteralPlusInUriFragmentJsonPointer() {
        MockServer.setStringResponse("{\"moby+dick\":\"whale\",\"moby dick\":\"book\"}");

        var body = Unirest.get(MockServer.GET)
                .asJson()
                .getBody()
                .getObject();

        assertEquals("whale", body.query("#/moby+dick"));
    }

    @Test
    void queryResponseArrayOutOfBoundsThrowsJsonPointerException() {
        MockServer.setStringResponse("{\"foo\":[\"bar\",\"baz\"]}");

        var body = Unirest.get(MockServer.GET)
                .asJson()
                .getBody()
                .getObject();

        assertThatThrownBy(() -> body.query("#/foo/2"))
                .isInstanceOf(JSONPointerException.class)
                .hasMessage("index 2 is out of bounds - the array has 2 elements");
        assertThatThrownBy(() -> body.query("/foo/-1"))
                .isInstanceOf(JSONPointerException.class)
                .hasMessage("index -1 is out of bounds - the array has 2 elements");
    }

    @Test
    void scientificNotationNumbersInJsonResponse() {
        MockServer.setStringResponse("{\"small\":1e-05,\"upper\":2E-4,\"large\":1e3}");

        var body = Unirest.get(MockServer.GET)
                .asJson()
                .getBody()
                .getObject();

        assertEquals(1e-05, body.get("small"));
        assertEquals(2E-4, body.opt("upper"));
        assertEquals(1000.0, body.toMap().get("large"));
    }

    private void assertJson(HttpResponse<JsonNode> i) {
        assertEquals("bar", i.getBody().getObject().getJSONObject("params").getJSONArray("foo").get(0));
    }
}
