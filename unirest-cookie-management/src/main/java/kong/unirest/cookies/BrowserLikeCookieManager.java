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

import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.CookieStore;
import java.net.HttpCookie;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.StringTokenizer;

/**
 * A {@link CookieManager} that preserves the distinction between host-only cookies and
 * cookies with an explicit Domain attribute. By default, it uses an in-memory
 * {@link BrowserLikeCookieStore} and a {@link BrowserLikeCookiePolicy}.
 * <p>
 * Cookies without a Domain attribute are passed to the store with a null domain. A custom
 * store must preserve their host-only scope for the response URI when storing, replacing,
 * and retrieving them. The default policy does not check public suffixes; supply a
 * {@link BrowserLikeCookiePolicy} with a public suffix matcher if needed.
 * </p>
 * <p>
 * Cookies with the {@code __Secure-} or {@code __Host-} prefix require HTTPS and the
 * Secure attribute. The {@code __Host-} prefix also requires an explicit {@code Path=/}
 * and no Domain attribute. Prefixes are matched case-insensitively.
 * </p>
 */
public class BrowserLikeCookieManager extends CookieManager {
    private volatile CookiePolicy acceptancePolicy;

    /**
     * Creates a manager with a browser-like in-memory store and domain policy.
     */
    public BrowserLikeCookieManager() {
        this(new BrowserLikeCookieStore(), new BrowserLikeCookiePolicy());
    }

    /**
     * Creates a manager with a public domain matcher which is also passed to the
     * BrowserLikeCookiePolicy
     * @param matcher the public domain matcher
     */
    public BrowserLikeCookieManager(PublicSuffixMatcher matcher){
        this(new BrowserLikeCookieStore(), new BrowserLikeCookiePolicy(matcher));
    }

    /**
     * Creates a manager with the given store and policy.
     *
     * @param store the cookie store; responsible for enforcing host-only scope
     * @param policy the policy used to accept or reject response cookies
     * @throws NullPointerException if either argument is null
     */
    public BrowserLikeCookieManager(CookieStore store, CookiePolicy policy) {
        super(store, policy);
        Objects.requireNonNull(policy);
        Objects.requireNonNull(store);
        setCookiePolicy(policy);
    }

    /**
     * Sets the cookie acceptance policy. A null value leaves the current policy unchanged.
     * For cookies without a Domain attribute, the policy sees the JDK's default domain
     * derived from the response host.
     *
     * @param policy the new policy, or null to leave it unchanged
     */
    @Override
    public void setCookiePolicy(CookiePolicy policy) {
        if (policy != null) {
            acceptancePolicy = policy;
            super.setCookiePolicy(policy);
        }
    }

    @Override
    public Map<String, List<String>> get(URI uri, Map<String, List<String>> requestHeaders) throws IOException {
        if (uri == null || requestHeaders == null) {
            throw new IllegalArgumentException("Argument is null");
        }
        var matches = new ArrayList<HttpCookie>();
        String path = CookiePaths.requestPath(uri);
        for (HttpCookie cookie : getCookieStore().get(uri)) {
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

    private static boolean matchesRequest(URI uri, String path, HttpCookie cookie) {
        String scheme = uri.getScheme();
        return CookiePaths.matches(path, cookie.getPath())
                && (!cookie.getSecure() || "https".equalsIgnoreCase(scheme))
                && (!cookie.isHttpOnly() || "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                && (cookie.getPortlist() == null || cookie.getPortlist().isEmpty()
                    || containsPort(cookie.getPortlist(), requestPort(uri)));
    }

    /**
     * Parses Set-Cookie and Set-Cookie2 response headers and passes accepted cookies to the
     * store. Malformed cookie headers are ignored, as are cookies rejected by the policy.
     *
     * @param uri the URI that received the response
     * @param responseHeaders the response headers
     * @throws IllegalArgumentException if either argument is null
     * @throws IOException declared by the inherited API; not thrown by this implementation
     */
    @Override
    public void put(URI uri, Map<String, List<String>> responseHeaders) throws IOException {
        if (uri == null || responseHeaders == null) {
            throw new IllegalArgumentException("Argument is null");
        }
        for (Map.Entry<String, List<String>> header : responseHeaders.entrySet()) {
            String name = header.getKey();
            if (name != null && (name.equalsIgnoreCase("Set-Cookie") || name.equalsIgnoreCase("Set-Cookie2"))) {
                for (String value : header.getValue()) {
                    storeCookies(uri, value);
                }
            }
        }
    }

    private void storeCookies(URI uri, String header) {
        try {
            var cookies = HttpCookie.parse(header);
            var cookieHeaders = cookies.size() == 1 ? List.of(header) : splitCookieHeaders(header);
            for (int i = 0; i < cookies.size(); i++) {
                HttpCookie cookie = cookies.get(i);
                applyMaxAge(cookie, cookieHeaders.get(i));
                if (!validCookiePrefix(uri, cookie)) {
                    continue;
                }
                setDefaultPath(uri, cookie);
                if (portMatches(uri, cookie) && shouldAccept(uri, cookie) && validCookiePrefix(uri, cookie)) {
                    getCookieStore().add(uri, cookie);
                }
            }
        } catch (IllegalArgumentException ignored) {
            // Ignore malformed cookie headers, as the JDK cookie manager does.
        }
    }

    private static List<String> splitCookieHeaders(String header) {
        var result = new ArrayList<String>();
        boolean quoted = false;
        int start = 0;
        for (int i = 0; i < header.length(); i++) {
            char character = header.charAt(i);
            if (character == '"') {
                quoted = !quoted;
            } else if (character == ',' && !quoted) {
                result.add(header.substring(start, i));
                start = i + 1;
            }
        }
        result.add(header.substring(start));
        return result;
    }

    private static void applyMaxAge(HttpCookie cookie, String header) {
        var attributes = new StringTokenizer(header, ";");
        attributes.nextToken();
        while (attributes.hasMoreTokens()) {
            String attribute = attributes.nextToken();
            int equals = attribute.indexOf('=');
            if (equals >= 0 && "Max-Age".equalsIgnoreCase(attribute.substring(0, equals).trim())) {
                String value = attribute.substring(equals + 1).trim();
                if (value.length() > 2 && ((value.startsWith("\"") && value.endsWith("\""))
                        || (value.startsWith("'") && value.endsWith("'")))) {
                    value = value.substring(1, value.length() - 1);
                }
                // HttpCookie treats -1 as a session cookie and can let Expires take precedence.
                cookie.setMaxAge(Math.max(0, Long.parseLong(value)));
            }
        }
    }

    private static boolean validCookiePrefix(URI uri, HttpCookie cookie) {
        String name = cookie.getName();
        boolean securePrefix = name.regionMatches(true, 0, "__Secure-", 0, "__Secure-".length());
        boolean hostPrefix = name.regionMatches(true, 0, "__Host-", 0, "__Host-".length());
        if (!securePrefix && !hostPrefix) {
            return true;
        }
        return "https".equalsIgnoreCase(uri.getScheme()) && cookie.getSecure()
                && (!hostPrefix || (cookie.getDomain() == null && "/".equals(cookie.getPath())));
    }

    private static void setDefaultPath(URI uri, HttpCookie cookie) {
        if (cookie.getPath() == null || !cookie.getPath().startsWith("/")) {
            cookie.setPath(CookiePaths.defaultPath(uri));
        }
    }

    private static boolean portMatches(URI uri, HttpCookie cookie) {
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

    private static int requestPort(URI uri) {
        int port = uri.getPort();
        return port != -1 ? port : ("https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80);
    }

    private static boolean containsPort(String ports, int port) {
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

    private boolean shouldAccept(URI uri, HttpCookie cookie) {
        boolean hostOnly = cookie.getDomain() == null;
        String host = uri.getHost();
        String defaultDomain = host != null && !host.contains(".") ? host + ".local" : host;
        // Policies receive the same default domain they would receive from CookieManager.
        if (hostOnly) {
            cookie.setDomain(defaultDomain);
        }
        try {
            return acceptancePolicy.shouldAccept(uri, cookie);
        } catch (Exception ignored) {
            return false;
        } finally {
            if (hostOnly && Objects.equals(defaultDomain, cookie.getDomain())) {
                cookie.setDomain(null);
            }
        }
    }
}
