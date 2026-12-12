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
package kong.unirest.cookies;

import org.junit.jupiter.api.Test;

import java.net.HttpCookie;
import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

class CookiePortsTest {
    private final CookiePorts ports = new CookiePorts();

    @Test
    void missingOrEmptyPortListAllowsAnyRequestPort() {
        var cookie = cookieWithPorts(null);
        var uri = URI.create("https://example.com:8443/");
        assertThat(ports.matchesRequest(uri, cookie)).isTrue();

        cookie.setPortlist("");
        assertThat(ports.matchesRequest(uri, cookie)).isTrue();
        assertThat(cookie.getPortlist()).isEmpty();
    }

    @Test
    void requestPortMustBeListedIncludingDefaultPorts() {
        var cookie = cookieWithPorts("80,443");
        assertThat(ports.matchesRequest(URI.create("http://example.com/"), cookie)).isTrue();
        assertThat(ports.matchesRequest(URI.create("https://example.com/"), cookie)).isTrue();
        assertThat(ports.matchesRequest(URI.create("https://example.com:8443/"), cookie)).isFalse();
    }

    @Test
    void emptyResponsePortListBindsToTheResponsePort() {
        var defaultPort = cookieWithPorts("");
        assertThat(ports.matchesResponse(URI.create("https://example.com/"), defaultPort)).isTrue();
        assertThat(defaultPort.getPortlist()).isEqualTo("443");

        var explicitPort = cookieWithPorts("");
        assertThat(ports.matchesResponse(URI.create("http://example.com:8080/"), explicitPort)).isTrue();
        assertThat(explicitPort.getPortlist()).isEqualTo("8080");
    }

    @Test
    void responsePortMustBeInANonemptyList() {
        var cookie = cookieWithPorts("80,8080");
        assertThat(ports.matchesResponse(URI.create("http://example.com:8080/"), cookie)).isTrue();
        assertThat(ports.matchesResponse(URI.create("https://example.com/"), cookie)).isFalse();
        assertThat(cookie.getPortlist()).isEqualTo("80,8080");
    }

    @Test
    void malformedPortEntriesAreHandledLikeTheJdk() {
        var uri = URI.create("https://example.com/");
        assertThat(ports.matchesRequest(uri, cookieWithPorts("invalid,443"))).isTrue();
        assertThat(ports.matchesRequest(uri, cookieWithPorts("80,,443"))).isFalse();
    }

    private HttpCookie cookieWithPorts(String portList) {
        var cookie = new HttpCookie("session", "abc");
        cookie.setPortlist(portList);
        return cookie;
    }
}
