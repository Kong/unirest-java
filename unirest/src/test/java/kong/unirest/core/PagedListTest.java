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

import com.google.common.base.Strings;
import kong.unirest.core.HttpResponse;
import kong.unirest.core.PagedList;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static java.util.Arrays.asList;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PagedListTest {

    @Test
    void canGetAllTheBodies() {
        PagedList<String> list = new PagedList<>();
        list.addAll(asList(
                mkRequest("foo"),
                mkRequest("bar"),
                mkRequest("baz")
                ));

        List<String> bodies = list.getBodies();
        assertEquals(Arrays.asList("foo","bar","baz"), bodies);
    }

    @Test
    void bodiesMustBeSuccessful() {
        PagedList<String> list = new PagedList<>();
        list.addAll(asList(
                mkRequest("foo"),
                mkRequest(null),
                mkRequest("baz")
        ));

        List<String> bodies = list.getBodies();
        assertEquals(Arrays.asList("foo","baz"), bodies);
    }

    @Test
    void canProcessSuccessfulResults() {
        PagedList<String> list = new PagedList<>();
        list.addAll(asList(
                mkRequest("foo"),
                mkRequest(null),
                mkRequest("baz")
        ));

        final List<String> processed = new ArrayList<>();
        list.ifSuccess(e -> processed.add(e.getBody()));
        assertEquals(Arrays.asList("foo","baz"), processed);
    }

    @Test
    void canProcessFailed() {
        PagedList<String> list = new PagedList<>();
        list.addAll(asList(
                mkRequest("foo"),
                mkRequest(null),
                mkRequest("baz")
        ));

        final List<String> processed = new ArrayList<>();
        list.ifFailure(e -> processed.add(e.getBody()));
        assertNull(processed.get(0));
    }

    @Test
    void crossOriginNextLinkDoesNotReceiveCredentialHeaders() {
        List<Headers> captured = new ArrayList<>();
        AtomicInteger call = new AtomicInteger();
        UnirestInstance uni = new UnirestInstance(new Config());
        uni.get("https://api.example.com/items")
                .header("Authorization", "Bearer secret")
                .header("Cookie", "session=secret")
                .header("Proxy-Authorization", "Basic secret")
                .header("X-Api-Key", "secret")
                .header("X-Auth-Token", "secret")
                .header("Accept", "application/json")
                .asPaged(req -> {
                    Headers copy = new Headers();
                    copy.putAll(req.getHeaders());
                    captured.add(copy);
                    return null;
                }, resp -> call.getAndIncrement() == 0
                        ? "https://evil.example/items?page=2" : null);

        Headers second = captured.get(1);
        assertEquals("", second.getFirst("Authorization"));
        assertEquals("", second.getFirst("Cookie"));
        assertEquals("", second.getFirst("Proxy-Authorization"));
        assertEquals("", second.getFirst("X-Api-Key"));
        assertEquals("", second.getFirst("X-Auth-Token"));
        assertEquals("application/json", second.getFirst("Accept"));
    }

    @SuppressWarnings("unchecked")
    private HttpResponse<String> mkRequest(String foo) {
        HttpResponse<String> r = mock(HttpResponse.class);
        when(r.getBody()).thenReturn(foo);
        when(r.isSuccess()).thenReturn(!Strings.isNullOrEmpty(foo));
        return r;
    }
}