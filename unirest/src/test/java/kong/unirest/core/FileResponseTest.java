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
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class FileResponseTest {

    @TempDir
    Path dir;

    @Test
    void closesTheContentStreamAfterWritingTheFile() throws IOException {
        var content = spy(new ByteArrayInputStream("hello".getBytes()));

        new FileResponse(response(content), dir.resolve("out").toString(), null);

        verify(content).close();
    }

    @Test
    void closesTheContentStreamWhenTheFileCannotBeWritten() throws IOException {
        var content = spy(new ByteArrayInputStream("hello".getBytes()));
        var existing = Files.createFile(dir.resolve("out")).toString();

        assertThrows(UnrecoverableException.class,
                () -> new FileResponse(response(content), existing, null));

        verify(content).close();
    }

    @Test
    void closesTheContentStreamWhenDownloadIsMonitored() throws IOException {
        var content = spy(new ByteArrayInputStream("hello".getBytes()));
        ProgressMonitor monitor = (field, fileName, bytesWritten, totalBytes) -> { };

        new FileResponse(response(content), dir.resolve("out").toString(), monitor);

        verify(content).close();
    }

    private RawResponse response(ByteArrayInputStream content) {
        var raw = mock(RawResponse.class);
        when(raw.getContent()).thenReturn(content);
        when(raw.getHeaders()).thenReturn(new Headers());
        return raw;
    }
}
