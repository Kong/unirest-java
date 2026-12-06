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

package kong.unirest.core.java;

import kong.unirest.core.DomainBoundaryCookieStore;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.CookieStore;
import java.net.HttpCookie;
import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * A CookieManager that tells the {@link DomainBoundaryCookieStore} which cookies were set without a Domain
 * attribute. The JDK's CookieManager gives those cookies the request host as their domain before the store
 * sees them, so they cannot be told apart from cookies that named the host in a Domain attribute, and the
 * JDK's matchers then send them to every subdomain of that host. RFC 6265 section 5.4 only sends them back
 * to the host that set them.
 */
class HostOnlyCookieManager extends CookieManager {

    private CookiePolicy policy;

    HostOnlyCookieManager(CookieStore store, CookiePolicy policy) {
        super(store, policy);
        this.policy = policy;
    }

    @Override
    public void setCookiePolicy(CookiePolicy cookiePolicy) {
        super.setCookiePolicy(cookiePolicy);
        this.policy = cookiePolicy;
    }

    // Same steps as java.net.CookieManager.put, except that the store learns whether the cookie had a Domain.
    @Override
    public void put(URI uri, Map<String, List<String>> responseHeaders) {
        if (uri == null || responseHeaders == null) {
            throw new IllegalArgumentException("Argument is null");
        }
        responseHeaders.forEach((name, values) -> {
            if ("Set-Cookie".equalsIgnoreCase(name) || "Set-Cookie2".equalsIgnoreCase(name)) {
                values.forEach(value -> store(uri, value));
            }
        });
    }

    private void store(URI uri, String header) {
        try {
            HttpCookie.parse(header).forEach(cookie -> accept(uri, cookie));
        } catch (IllegalArgumentException e) {
            // invalid set-cookie header, ignored like the JDK does
        }
    }

    private void accept(URI uri, HttpCookie cookie) {
        if (cookie.getPath() == null) {
            cookie.setPath(defaultPath(uri));
        }
        boolean hostOnly = cookie.getDomain() == null;
        if (hostOnly) {
            cookie.setDomain(effectiveHost(uri));
        }
        if (portMatches(uri, cookie) && shouldAccept(uri, cookie)) {
            CookieStore store = getCookieStore();
            if (store instanceof DomainBoundaryCookieStore) {
                ((DomainBoundaryCookieStore) store).add(uri, cookie, hostOnly);
            } else {
                store.add(uri, cookie);
            }
        }
    }

    private boolean shouldAccept(URI uri, HttpCookie cookie) {
        try {
            return policy == null || policy.shouldAccept(uri, cookie);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String defaultPath(URI uri) {
        String path = uri.getPath();
        if (!path.endsWith("/")) {
            int i = path.lastIndexOf('/');
            path = i > 0 ? path.substring(0, i + 1) : "/";
        }
        return path;
    }

    private static String effectiveHost(URI uri) {
        String host = uri.getHost();
        if (host != null && !host.contains(".")) {
            host += ".local";
        }
        return host;
    }

    private static boolean portMatches(URI uri, HttpCookie cookie) {
        String ports = cookie.getPortlist();
        if (ports == null) {
            return true;
        }
        int port = uri.getPort();
        if (port == -1) {
            port = "https".equals(uri.getScheme()) ? 443 : 80;
        }
        if (ports.isEmpty()) {
            cookie.setPortlist(String.valueOf(port));
            return true;
        }
        for (String p : ports.split(",")) {
            try {
                if (Integer.parseInt(p) == port) {
                    return true;
                }
            } catch (NumberFormatException e) {
                // not a port, keep looking
            }
        }
        return false;
    }
}
