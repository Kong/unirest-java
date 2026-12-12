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

import java.net.HttpCookie;
import java.net.URI;

class CookiePorts {
    boolean matchesRequest(URI uri, HttpCookie cookie) {
        String ports = cookie.getPortlist();
        return ports == null || ports.isEmpty() || containsPort(ports, requestPort(uri));
    }

    boolean matchesResponse(URI uri, HttpCookie cookie) {
        String ports = cookie.getPortlist();
        if (ports == null) {
            return true;
        }
        int port = requestPort(uri);
        if (ports.isEmpty()) {
            cookie.setPortlist(Integer.toString(port));
            return true;
        }
        return containsPort(ports, port);
    }

    private int requestPort(URI uri) {
        int port = uri.getPort();
        return port != -1 ? port : ("https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80);
    }

    private boolean containsPort(String ports, int port) {
        for (String value : ports.split(",")) {
            if (value.isEmpty()) {
                return false;
            }
            try {
                if (Integer.parseInt(value) == port) {
                    return true;
                }
            } catch (NumberFormatException ignored) {
                // Ignore invalid ports, as the JDK cookie manager does.
            }
        }
        return false;
    }
}
