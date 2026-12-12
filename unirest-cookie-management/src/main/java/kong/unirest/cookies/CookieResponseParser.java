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
    List<HttpCookie> parse(String header) {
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
}
