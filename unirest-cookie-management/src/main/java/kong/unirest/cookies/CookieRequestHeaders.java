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

import java.net.CookieStore;
import java.net.HttpCookie;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

class CookieRequestHeaders {
    private final CookiePaths paths;
    private final CookiePorts ports;

    CookieRequestHeaders(CookiePaths paths, CookiePorts ports) {
        this.paths = paths;
        this.ports = ports;
    }

    Map<String, List<String>> create(URI uri, CookieStore store) {
        var matches = new ArrayList<HttpCookie>();
        String path = paths.requestPath(uri);
        for (HttpCookie cookie : store.get(uri)) {
            if (matchesRequest(uri, path, cookie)) {
                matches.add(cookie);
            }
        }
        matches.sort(Comparator.comparingInt((HttpCookie cookie) -> cookie.getPath().length()).reversed());
        var headers = new ArrayList<String>();
        if (!matches.isEmpty() && matches.get(0).getVersion() > 0) {
            headers.add("$Version=\"1\"");
        }
        for (HttpCookie cookie : matches) {
            headers.add(cookie.toString());
        }
        return Map.of("Cookie", Collections.unmodifiableList(headers));
    }

    private boolean matchesRequest(URI uri, String path, HttpCookie cookie) {
        String scheme = uri.getScheme();
        return paths.matches(path, cookie.getPath())
                && (!cookie.getSecure() || "https".equalsIgnoreCase(scheme))
                && (!cookie.isHttpOnly() || "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                && ports.matchesRequest(uri, cookie);
    }
}
