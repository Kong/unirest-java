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

import java.io.InputStreamReader;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.charset.IllegalCharsetNameException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static kong.unirest.core.HeaderNames.CONTENT_TYPE;

public abstract class RawResponseBase<T> implements RawResponse {

    private static final Pattern CHARSET_PATTERN = Pattern.compile("(?i)\\bcharset=\\s*\"?([^\\s;\"]*)");
    private final HttpRequestSummary reqSummary;
    private final HttpResponse<T> response;
    protected Config config;

    protected RawResponseBase(HttpResponse<T> response, Config config, HttpRequestSummary summary){
        this.response = response;
        this.config = config;
        this.reqSummary = summary;
    }

    protected HttpResponse<T> getResponse(){
        return response;
    }

    @Override
    public int getStatus() {
        return response.statusCode();
    }

    @Override
    public String getStatusText() {
        return "";
    }

    @Override
    public Headers getHeaders() {
        Headers h = new Headers();
        response.headers().map()
                .entrySet()
                .forEach(e -> {
                    e.getValue().forEach(v -> h.add(e.getKey(), v));
                });
        return h;
    }

    @Override
    public InputStreamReader getContentReader() {
        return new InputStreamReader(getContent(), Charset.forName(getCharSet()));
    }

    @Override
    public String getContentType() {
        return getResponse().headers()
                .firstValue(CONTENT_TYPE)
                .orElse("");
    }

    @Override
    public String getEncoding() {
        if (hasContent()) {
            String s = response.headers().firstValue(HeaderNames.CONTENT_ENCODING)
                    .orElse("");
            return s;
        }
        return "";
    }

    protected String getCharSet() {
        String contentType = getContentType();
        String responseCharset = getCharsetFromContentType(contentType);
        if (responseCharset != null && !responseCharset.trim().equals("") && isSupportedCharset(responseCharset)) {
            return responseCharset;
        }
        return config.getDefaultResponseEncoding();
    }

    private boolean isSupportedCharset(String charset) {
        try {
            return Charset.isSupported(charset);
        } catch (IllegalCharsetNameException e) {
            return false;
        }
    }

    /**
     * Parse out a charset from a content type header.
     *
     * @param contentType e.g. "text/html; charset=EUC-JP"
     * @return "EUC-JP", or null if not found. Charset is trimmed and uppercased.
     */
    private String getCharsetFromContentType(String contentType) {
        if (contentType == null) {
            return null;
        }

        Matcher m = CHARSET_PATTERN.matcher(contentType);
        if (m.find()) {
            return m.group(1).trim().toUpperCase(Locale.ROOT);
        }
        return null;
    }

    @Override
    public Config getConfig() {
        return config;
    }

    @Override
    public HttpResponseSummary toSummary() {
        return new ResponseSummary(this);
    }

    @Override
    public HttpRequestSummary getRequestSummary() {
        return reqSummary;
    }
}
