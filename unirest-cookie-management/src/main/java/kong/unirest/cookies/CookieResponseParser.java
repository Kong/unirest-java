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
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

class CookieResponseParser {
    List<HttpCookie> parse(String headerName, String header) {
        return "Set-Cookie2".equalsIgnoreCase(headerName) ? parseSetCookie2(header) : List.of(parseSetCookie(header));
    }

    // RFC 6265 section 5.2: a Set-Cookie header is always one cookie, and a comma is part of its value.
    private HttpCookie parseSetCookie(String header) {
        var sections = new StringTokenizer(header, ";");
        String pair = sections.hasMoreTokens() ? sections.nextToken() : "";
        int equals = pair.indexOf('=');
        if (equals < 0) {
            throw new IllegalArgumentException("Invalid cookie name-value pair");
        }
        var cookie = new HttpCookie(pair.substring(0, equals).trim(), unquote(pair.substring(equals + 1).trim()));
        cookie.setVersion(0);
        while (sections.hasMoreTokens()) {
            applyAttribute(cookie, sections.nextToken());
        }
        applyMaxAge(cookie, header);
        return cookie;
    }

    private void applyAttribute(HttpCookie cookie, String attribute) {
        int equals = attribute.indexOf('=');
        String name = (equals < 0 ? attribute : attribute.substring(0, equals)).trim();
        String value = equals < 0 ? null : unquote(attribute.substring(equals + 1).trim());
        if ("Secure".equalsIgnoreCase(name)) {
            cookie.setSecure(true);
        } else if ("HttpOnly".equalsIgnoreCase(name)) {
            cookie.setHttpOnly(true);
        } else if ("Domain".equalsIgnoreCase(name) && cookie.getDomain() == null) {
            cookie.setDomain(value);
        } else if ("Path".equalsIgnoreCase(name) && cookie.getPath() == null) {
            cookie.setPath(value);
        } else if ("Port".equalsIgnoreCase(name) && cookie.getPortlist() == null) {
            cookie.setPortlist(value == null ? "" : value);
        } else if ("Expires".equalsIgnoreCase(name) && value != null && cookie.getMaxAge() < 0) {
            // HttpCookie knows the date formats, and does not split a header that has Expires.
            cookie.setMaxAge(HttpCookie.parse("name=; Expires=" + value).get(0).getMaxAge());
        }
    }

    private List<HttpCookie> parseSetCookie2(String header) {
        var cookies = HttpCookie.parse(header);
        var cookieHeaders = cookies.size() == 1 ? List.of(header) : splitCookieHeaders(header);
        for (int i = 0; i < cookies.size(); i++) {
            applyMaxAge(cookies.get(i), cookieHeaders.get(i));
        }
        return cookies;
    }

    private List<String> splitCookieHeaders(String header) {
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

    private void applyMaxAge(HttpCookie cookie, String header) {
        var attributes = new StringTokenizer(header, ";");
        attributes.nextToken();
        while (attributes.hasMoreTokens()) {
            String attribute = attributes.nextToken();
            int equals = attribute.indexOf('=');
            if (equals >= 0 && "Max-Age".equalsIgnoreCase(attribute.substring(0, equals).trim())) {
                String value = unquote(attribute.substring(equals + 1).trim());
                // HttpCookie treats -1 as a session cookie and can let Expires take precedence.
                cookie.setMaxAge(Math.max(0, Long.parseLong(value)));
            }
        }
    }

    private String unquote(String value) {
        if (value.length() > 2 && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }
}
