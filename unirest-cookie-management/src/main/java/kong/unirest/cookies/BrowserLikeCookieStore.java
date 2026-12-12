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
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Wraps JDK {@link CookieStore} instances, separating cookies by their case-sensitive names
 * and filtering domain matches that do not start on a label boundary.
 * <p>
 * Cookies added with no domain are host-only. This store also drops matches that do not
 * start on a dot and ignores cookies from a non-https response that are Secure or would
 * replace a Secure cookie.
 * </p>
 */
public class BrowserLikeCookieStore implements CookieStore {

    private final Map<String, CookieStore> stores = new LinkedHashMap<>();
    private final Map<HttpCookie, String> hostOnlyCookies = new IdentityHashMap<>();

    @Override
    public synchronized void add(URI uri, HttpCookie cookie) {
        String host = uri == null ? null : uri.getHost();
        boolean hostOnly = cookie.getDomain() == null && host != null;
        if (hostOnly) {
            cookie.setDomain(host.contains(".") ? host : host + ".local");
        } else if (cookie.getDomain() != null) {
            cookie.setDomain(withoutLeadingDot(cookie.getDomain()));
        }
        if (uri != null && !"https".equalsIgnoreCase(uri.getScheme())
                && (cookie.getSecure() || replacesASecureCookie(cookie))) {
            return;
        }
        stores.computeIfAbsent(cookie.getName(), name -> new CookieManager().getCookieStore()).add(uri, cookie);
        if (hostOnly) {
            hostOnlyCookies.put(cookie, host);
        }
        removeStaleHostOnlyCookies();
    }

    @Override
    public synchronized List<HttpCookie> get(URI uri) {
        removeStaleHostOnlyCookies();
        return stores.values().stream()
                .flatMap(store -> store.get(uri).stream())
                .filter(cookie -> !hostOnlyCookies.containsKey(cookie)
                        || (uri.getHost() != null && uri.getHost().equalsIgnoreCase(hostOnlyCookies.get(cookie))))
                .filter(cookie -> !matchesPartOfALabel(cookie.getDomain(), uri.getHost()))
                .collect(Collectors.toList());
    }

    @Override
    public synchronized List<HttpCookie> getCookies() {
        removeStaleHostOnlyCookies();
        return Collections.unmodifiableList(stores.values().stream()
                .flatMap(store -> store.getCookies().stream())
                .collect(Collectors.toList()));
    }

    @Override
    public synchronized List<URI> getURIs() {
        removeStaleHostOnlyCookies();
        return Collections.unmodifiableList(stores.values().stream()
                .flatMap(store -> store.getURIs().stream())
                .distinct()
                .collect(Collectors.toList()));
    }

    @Override
    public synchronized boolean remove(URI uri, HttpCookie cookie) {
        CookieStore store = stores.get(cookie.getName());
        if (store == null) {
            return false;
        }
        HttpCookie normalized = (HttpCookie) cookie.clone();
        if (normalized.getDomain() != null) {
            normalized.setDomain(withoutLeadingDot(normalized.getDomain()));
        }
        boolean removed = store.remove(uri, normalized);
        removeStaleHostOnlyCookies();
        return removed;
    }

    @Override
    public synchronized boolean removeAll() {
        boolean removed = false;
        for (CookieStore store : stores.values()) {
            removed = store.removeAll() || removed;
        }
        stores.clear();
        hostOnlyCookies.clear();
        return removed;
    }

    private void removeStaleHostOnlyCookies() {
        Map<HttpCookie, Boolean> current = new IdentityHashMap<>();
        stores.values().forEach(store -> store.getCookies().forEach(cookie -> current.put(cookie, true)));
        hostOnlyCookies.keySet().removeIf(cookie -> !current.containsKey(cookie));
        stores.values().removeIf(store -> store.getCookies().isEmpty());
    }

    private boolean replacesASecureCookie(HttpCookie cookie) {
        CookieStore store = stores.get(cookie.getName());
        return store != null && store.getCookies().stream()
                .anyMatch(c -> c.getSecure()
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
