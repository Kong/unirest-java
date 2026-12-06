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

import java.net.CookieManager;
import java.net.CookieStore;
import java.net.HttpCookie;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Wraps the JDK's default {@link CookieStore}, which compares a cookie's domain to the request
 * host as a plain string suffix, so a cookie from example.com also matches notexample.com.
 * A domain without a leading dot is the normal case because the JDK uses the request host as
 * the domain of any cookie that does not set one.
 * <p>
 * Everything else is left to the JDK, this only drops matches that do not start on a dot,
 * and like browsers (RFC 6265bis section 5.7) it ignores cookies from a non-https response
 * that are Secure or would replace a Secure cookie.
 * </p>
 * <p>
 * Cookies that were set without a Domain attribute are only returned for the host that set
 * them (RFC 6265 section 5.4), not for its subdomains, when they are added through
 * {@link #add(URI, HttpCookie, boolean)}, which the client's CookieManager does.
 * </p>
 */
public class DomainBoundaryCookieStore implements CookieStore {

    private final CookieStore store = new CookieManager().getCookieStore();
    private final Set<HttpCookie> hostOnly = ConcurrentHashMap.newKeySet();

    @Override
    public void add(URI uri, HttpCookie cookie) {
        add(uri, cookie, false);
    }

    /**
     * Adds a cookie, remembering whether it was set without a Domain attribute. Such host-only
     * cookies are only returned by {@link #get(URI)} for the host that set them.
     * @param uri the URI of the response that set the cookie
     * @param cookie the cookie
     * @param hostOnlyCookie true if the Set-Cookie header had no Domain attribute
     */
    public void add(URI uri, HttpCookie cookie, boolean hostOnlyCookie) {
        if (uri != null && !"https".equalsIgnoreCase(uri.getScheme())
                && (cookie.getSecure() || replacesASecureCookie(cookie))) {
            return;
        }
        store.add(uri, cookie);
        hostOnly.remove(cookie);
        if (hostOnlyCookie && !cookie.hasExpired()) {
            hostOnly.add(cookie);
        }
    }

    @Override
    public List<HttpCookie> get(URI uri) {
        hostOnly.removeIf(HttpCookie::hasExpired);
        return store.get(uri).stream()
                .filter(cookie -> !matchesPartOfALabel(cookie.getDomain(), uri.getHost()))
                .filter(cookie -> !hostOnly.contains(cookie) || isHost(cookie.getDomain(), uri.getHost()))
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
    public boolean remove(URI uri, HttpCookie cookie) {
        hostOnly.remove(cookie);
        return store.remove(uri, cookie);
    }

    @Override
    public boolean removeAll() {
        hostOnly.clear();
        return store.removeAll();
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

    // the CookieManager gives cookies from a dotless host such as localhost the domain host.local
    private static boolean isHost(String domain, String host) {
        return host != null && (domain.equalsIgnoreCase(host) || domain.equalsIgnoreCase(host + ".local"));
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
