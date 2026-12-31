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

import kong.unirest.core.FilePart;
import org.junit.jupiter.api.Test;

import java.io.File;

import static org.junit.jupiter.api.Assertions.*;

class FilePartTest {

    private final FilePart part = new FilePart(new File("./foo.xml"), "uploadFile", "application/xml");

    @Test
    void filePartsAreFiles() {
        assertTrue(part.isFile());
    }

    @Test
    void filePartToString() {
        assertEquals("uploadFile=foo.xml", part.toString());
    }

    @Test
    void customFileNameOverridesFileBaseName() {
        var customPart = new FilePart(new File("./pequod.xml"), "uploadFile", "application/xml", "moby-dick.xml", null);

        assertEquals("moby-dick.xml", customPart.getFileName());
        assertEquals("uploadFile=moby-dick.xml", customPart.toString());
    }

    @Test
    void nullCustomFileNameFallsBackToFileBaseName() {
        var fallbackPart = new FilePart(new File("./pequod.xml"), "uploadFile", "application/xml", null, null);

        assertEquals("pequod.xml", fallbackPart.getFileName());
        assertEquals("uploadFile=pequod.xml", fallbackPart.toString());
    }
}