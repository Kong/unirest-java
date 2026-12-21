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

import kong.unirest.core.Config;
import kong.unirest.core.HttpRequestSummary;
import kong.unirest.core.RawResponse;
import kong.unirest.core.RawResponseBase;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.http.HttpResponse;

class EmptyResponse extends RawResponseBase<Void> {

    public EmptyResponse(HttpResponse<Void> execute, Config config, HttpRequestSummary reqSum) {
        super(execute, config, reqSum);
    }

    @Override
    public InputStream getContent() {
        var in = InputStream.nullInputStream();
        try {
            in.close();
        } catch (IOException e) {
             // can't actually happen for the null stream
        }
        return in;
    }

    @Override
    public byte[] getContentAsBytes() {
        return new byte[0];
    }

    @Override
    public String getContentAsString() {
        return "";
    }

    @Override
    public String getContentAsString(String charset) {
        return "";
    }

    @Override
    public boolean hasContent() {
        return false;
    }
}
