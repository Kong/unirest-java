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
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class DefultResponseTest extends Base {

    @Test
    void defaultResponseWorksWithHeaders(){
        var i = Unirest.spawnInstance();
        var mock = MockClient.register(i);

        mock.defaultResponse().withStatus(500);

        var response = i.get("http://fake-url")
                .header("header1", "value1")
                .asEmpty();

        assertThat(response.getStatus()).isEqualTo(500);
    }

    @Test
    void invocationsAreCountedPerUrlWhenUsingTheDefaultResponse() {
        client.defaultResponse().thenReturn("default");

        assertEquals("default", Unirest.get(path).asString().getBody());
        assertEquals("default", Unirest.get(otherPath).asString().getBody());
        assertEquals("default", Unirest.get(otherPath).asString().getBody());

        // each URL should only count its own requests
        client.assertThat(HttpMethod.GET, path).wasInvokedTimes(1);
        client.assertThat(HttpMethod.GET, otherPath).wasInvokedTimes(2);
    }

    @Test
    void verifyingTheDefaultResponseCountsRequestsToAllUrls() {
        var defaultResponse = client.defaultResponse();
        defaultResponse.thenReturn("default");

        Unirest.get(path).asString();
        Unirest.get(otherPath).asString();
        Unirest.get(otherPath).asString();

        defaultResponse.verify(Times.exactly(3));
    }

    @Test
    void consultTheDefaultWhenAllExpectsMiss() {
        client.defaultResponse().withStatus(500);
        client.expect(HttpMethod.GET).header("q","w");

        var response = Unirest.get("http://localhost").asEmpty();

        assertThat(response.getStatus()).isEqualTo(500);

    }
}
