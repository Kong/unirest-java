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

import java.net.CookieManager;
import java.net.CookieStore;
import java.net.HttpCookie;
import java.net.URI;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Wraps the JDK's default {@link CookieStore}, which compares a cookie's domain to the request
 * host as a plain string suffix, so a cookie from example.com also matches notexample.com.
 * <p>
 * Cookies added with no domain are host-only. This store also drops matches that do not
 * start on a dot and ignores cookies from a non-https response that are Secure or would
 * replace a Secure cookie.
 * </p>
 */
public class BrowserLikeCookieStore implements CookieStore {

    private final CookieStore store = new CookieManager().getCookieStore();
    private final Map<HttpCookie, String> hostOnlyCookies = new IdentityHashMap<>();

    @Override
    public synchronized void add(URI uri, HttpCookie cookie) {
        String host = uri == null ? null : uri.getHost();
        boolean hostOnly = cookie.getDomain() == null && host != null;
        if (hostOnly) {
            cookie.setDomain(host.contains(".") ? host : host + ".local");
        }
        if (uri != null && !"https".equalsIgnoreCase(uri.getScheme())
                && (cookie.getSecure() || replacesASecureCookie(cookie))) {
            return;
        }
        store.add(uri, cookie);
        if (hostOnly) {
            hostOnlyCookies.put(cookie, host);
        }
        removeStaleHostOnlyCookies();
    }

    @Override
    public synchronized List<HttpCookie> get(URI uri) {
        removeStaleHostOnlyCookies();
        return store.get(uri).stream()
                .filter(cookie -> !hostOnlyCookies.containsKey(cookie)
                        || (uri.getHost() != null && uri.getHost().equalsIgnoreCase(hostOnlyCookies.get(cookie))))
                .filter(cookie -> !matchesPartOfALabel(cookie.getDomain(), uri.getHost()))
                .collect(Collectors.toList());
    }

    @Override
    public List<HttpCookie> getCookies() {
        return store.getCookies();
    }

    @Override
    public List<URI> getURIs() {
        return store.getURIs();
    }

    @Override
    public synchronized boolean remove(URI uri, HttpCookie cookie) {
        boolean removed = store.remove(uri, cookie);
        removeStaleHostOnlyCookies();
        return removed;
    }

    @Override
    public synchronized boolean removeAll() {
        boolean removed = store.removeAll();
        hostOnlyCookies.clear();
        return removed;
    }

    private void removeStaleHostOnlyCookies() {
        Map<HttpCookie, Boolean> current = new IdentityHashMap<>();
        store.getCookies().forEach(cookie -> current.put(cookie, true));
        hostOnlyCookies.keySet().removeIf(cookie -> !current.containsKey(cookie));
    }

    private boolean replacesASecureCookie(HttpCookie cookie) {
        return store.getCookies().stream()
                .anyMatch(c -> c.getSecure()
                        && c.getName().equalsIgnoreCase(cookie.getName())
                        && domainsOverlap(c.getDomain(), cookie.getDomain())
                        && pathMatches(cookie.getPath(), c.getPath()));
    }

    private static boolean domainsOverlap(String a, String b) {
        if (a == null || b == null) {
            return a == b;
        }
        a = withoutLeadingDot(a).toLowerCase(Locale.ROOT);
        b = withoutLeadingDot(b).toLowerCase(Locale.ROOT);
        return a.equals(b) || a.endsWith("." + b) || b.endsWith("." + a);
    }

    private static String withoutLeadingDot(String domain) {
        return domain.startsWith(".") ? domain.substring(1) : domain;
    }

    private static boolean pathMatches(String path, String cookiePath) {
        if (path == null || cookiePath == null) {
            return true;
        }
        return path.equals(cookiePath)
                || (path.startsWith(cookiePath) && (cookiePath.endsWith("/") || path.charAt(cookiePath.length()) == '/'));
    }

    private static boolean matchesPartOfALabel(String domain, String host) {
        if (domain == null || host == null || domain.startsWith(".")) {
            return false;
        }
        int start = host.length() - domain.length();
        return start > 0
                && host.regionMatches(true, start, domain, 0, domain.length())
                && host.charAt(start - 1) != '.';
    }
}
