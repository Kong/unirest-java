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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HttpRequestMultiPartTest {

    @Test
    void addingAFieldToACopyDoesNotChangeTheOriginal() {
        var original = new HttpRequestBody(new Config(), HttpMethod.POST, "http://pequod.example/whales")
                .field("ship", "Pequod");

        HttpRequestMultiPart copy = RequestFactory.copy(original);
        copy.field("captain", "Ahab");

        assertThat(original.multiParts()).extracting(BodyPart::getName).containsExactly("ship");
        assertThat(copy.multiParts()).extracting(BodyPart::getName).containsExactly("ship", "captain");
    }

    @Test
    void copyConstructorPreservesMultipartMode() {
        var config = new Config();
        var original = new HttpRequestBody(config, HttpMethod.POST, "http://pequod.example/whales")
                .field("captain", "ahab")
                .mode(MultipartMode.STRICT);

        HttpRequestMultiPart copy = RequestFactory.copy((HttpRequestMultiPart) original);

        assertThat(copy.getMode()).isEqualTo(MultipartMode.STRICT);
    }

    @Test
    void copyConstructorPreservesRfc6532Mode() {
        var config = new Config();
        var original = new HttpRequestBody(config, HttpMethod.POST, "http://pequod.example/whales")
                .field("narrator", "ishmael")
                .mode(MultipartMode.RFC6532);

        HttpRequestMultiPart copy = RequestFactory.copy((HttpRequestMultiPart) original);

        assertThat(copy.getMode()).isEqualTo(MultipartMode.RFC6532);
    }
}
