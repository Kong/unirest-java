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

import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;

import static java.util.Locale.ROOT;

/**
 * A {@link CookiePolicy} that accepts cookies only when their Domain attribute matches the
 * request host or a parent domain of it, following the domain-matching rules in RFC 6265
 * section 5.1.3. Host-only cookies, which have no Domain attribute, are accepted.
 * <p>
 * {@link CookiePolicy#ACCEPT_ORIGINAL_SERVER} is stricter than this: it rejects an explicit
 * Domain on dotless hosts such as localhost and Domain values without a leading dot.
 * </p>
 * <p>
 * By default, this policy does not check whether a Domain is a public suffix. Supply a
 * {@link PublicSuffixMatcher} to reject public-suffix domains set by subdomains. A public
 * suffix matching the request host is treated as host-only.
 * </p>
 */
public class BrowserLikeCookiePolicy implements CookiePolicy {

    private final PublicSuffixMatcher publicSuffixes;

    /**
     * Creates a policy that checks domain matching without checking public suffixes.
     */
    public BrowserLikeCookiePolicy() {
        this((d) -> false);
    }

    /**
     * Creates a policy that checks domains against public suffixes.
     *
     * @param publicSuffixes matcher used to identify public suffixes
     */
    public BrowserLikeCookiePolicy(PublicSuffixMatcher publicSuffixes) {
        this.publicSuffixes = publicSuffixes;
    }

    /**
     * Determines whether a cookie may be accepted for the given request URI.
     *
     * @param uri the URI that supplied the cookie
     * @param cookie the cookie to validate; its domain is cleared if it matches the request
     *               host and is a public suffix
     * @return {@code true} if the cookie has no Domain attribute or its domain matches the
     *         request host; {@code false} otherwise
     */
    @Override
    public boolean shouldAccept(URI uri, HttpCookie cookie) {
        String domain = cookie.getDomain();
        if (domain == null) {
            return true;
        }
        String host = uri.getHost();
        if (host == null) {
            return false;
        }
        if (domain.startsWith(".")) {
            domain = domain.substring(1);
        }
        host = host.toLowerCase(ROOT);
        domain = domain.toLowerCase(ROOT);

        if(publicSuffixes.isDomainOnlyPublicSuffix(domain)){
            if (!host.equals(domain)) {
                return false;
            }
            cookie.setDomain(null);
        }

        if (host.equals(domain)) {
            return true;
        }

        // A domain made only of numeric labels is part of an IP address, never a
        // registrable domain that other hosts can share.
        if (isNumericLabels(domain)) {
            return false;
        }

        if (domain.indexOf('.') == -1) {
            return false;
        }

        if (host.indexOf('.') == -1) {
            return HttpCookie.domainMatches(domain, host);
        }
        return !isIpAddress(host) && host.endsWith("." + domain);
    }

    private static boolean isIpAddress(String host) {
        // Octets may be written with leading zeros (0177.0.0.1 is 177.0.0.1), so
        // an octet is not limited to three digits.
        return host.startsWith("[") || host.indexOf(':') >= 0 || isNumericLabels(host);
    }

    private static boolean isNumericLabels(String value) {
        if (value.isEmpty()) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c != '.' && (c < '0' || c > '9')) {
                return false;
            }
        }
        return value.charAt(0) != '.' && value.charAt(value.length() - 1) != '.'
                && !value.contains("..");
    }
}
