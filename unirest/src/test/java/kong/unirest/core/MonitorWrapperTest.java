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


import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class MonitorWrapperTest {

    private RecordingMonitor recorder;
    private TestRawResponse rawResponse;
    private TrackingStream source;
    private InputStream stream;

    @BeforeEach
    void setUp() {
        recorder = new RecordingMonitor();
        rawResponse = new TestRawResponse(null);
        rawResponse.getHeaders().add("Content-Length", "5");
        source = new TrackingStream("hello".getBytes());
        stream = new MonitoringInputStream(source, recorder, "", rawResponse);
    }

    @Test
    void dontRecordTwice() {
        String result = readStreamToString(stream);

        assertEquals("hello", result);

        assertEquals(5, recorder.bytesWritten);
        assertEquals(5, recorder.totalBytes);
        assertEquals(1, recorder.calls);
    }

    @Test
    void dontRecordTwice_directAccess() throws Exception {
        while(stream.read() > -1){}

        assertEquals(5, recorder.bytesWritten);
        assertEquals(5, recorder.totalBytes);
        assertEquals(5, recorder.calls);
    }

    @Test
    void dontRecordTwice_directAccess_2() throws Exception {
        byte[] buffer = new byte[5];
        assertEquals(5, stream.read(buffer));
        assertEquals(-1, stream.read(buffer));

        assertEquals(5, recorder.bytesWritten);
        assertEquals(5, recorder.totalBytes);
        assertEquals(1, recorder.calls);
    }

    @Test
    void dontRecordTwice_directAccess_3() throws Exception {
        byte[] buffer = new byte[5];
        assertEquals(5, stream.read(buffer, 0, buffer.length));
        assertEquals(-1, stream.read(buffer, 0, buffer.length));

        assertEquals(5, recorder.bytesWritten);
        assertEquals(5, recorder.totalBytes);
        assertEquals(1, recorder.calls);
    }

    @Test
    void reportsEmptyDownloadOnce() throws Exception {
        TestRawResponse emptyResponse = new TestRawResponse(null);
        emptyResponse.getHeaders().add("Content-Length", "0");
        InputStream emptyStream = new MonitoringInputStream(
                new ByteArrayInputStream(new byte[0]), recorder, "", emptyResponse);

        byte[] buffer = new byte[5];
        assertEquals(-1, emptyStream.read(buffer, 0, buffer.length));
        assertEquals(-1, emptyStream.read(buffer));
        assertEquals(-1, emptyStream.read());

        assertEquals(1, recorder.calls);
        assertEquals(0L, recorder.bytesWritten);
        assertEquals(0L, recorder.totalBytes);
    }

    @Test
    void progressAccumulatesAcrossPartialReads() throws Exception {
        byte[] buffer = new byte[2];
        assertEquals(2, stream.read(buffer, 0, 2));
        assertEquals(2, stream.read(buffer));
        assertEquals('o', stream.read());
        assertEquals(-1, stream.read());

        assertEquals(List.of(2L, 4L, 5L), recorder.progress);
    }

    @Test
    void readsAtAnOffsetIntoTheBuffer() throws Exception {
        byte[] buffer = new byte[7];
        assertEquals(5, stream.read(buffer, 2, 5));

        assertEquals("hello", new String(buffer, 2, 5));
        assertEquals(List.of(5L), recorder.progress);
    }

    @Test
    void defaultBulkMethodsAreMonitored() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        stream.transferTo(out);

        assertEquals("hello", out.toString());
        assertEquals(5L, recorder.bytesWritten);
    }

    @Test
    void readAllBytesIsMonitored() throws Exception {
        assertEquals("hello", new String(stream.readAllBytes()));
        assertEquals(5L, recorder.bytesWritten);
    }

    @Test
    void passesFieldAndFileNameToMonitor() throws Exception {
        stream = new MonitoringInputStream(new ByteArrayInputStream("hi".getBytes()), recorder, "file.txt", rawResponse);
        stream.read();

        assertEquals("body", recorder.field);
        assertEquals("file.txt", recorder.fileName);
    }

    @Test
    void fileNameMayBeNull() throws Exception {
        stream = new MonitoringInputStream(new ByteArrayInputStream("hi".getBytes()), recorder, (String) null, rawResponse);
        stream.read();

        assertEquals("body", recorder.field);
        assertNull(recorder.fileName);
    }

    @Test
    void pathConstructorUsesTheFileNameOnly() throws Exception {
        stream = new MonitoringInputStream(new ByteArrayInputStream("hi".getBytes()), recorder,
                Paths.get("some", "dir", "download.bin"), rawResponse);
        stream.read();

        assertEquals("download.bin", recorder.fileName);
    }

    @Test
    void requiredArguments() {
        InputStream in = new ByteArrayInputStream(new byte[0]);

        assertEquals("Original InputStream is required",
                assertThrows(NullPointerException.class,
                        () -> new MonitoringInputStream(null, recorder, "", rawResponse)).getMessage());
        assertEquals("ProgressMonitor is required",
                assertThrows(NullPointerException.class,
                        () -> new MonitoringInputStream(in, null, "", rawResponse)).getMessage());
        assertEquals("RawResponse is required",
                assertThrows(NullPointerException.class,
                        () -> new MonitoringInputStream(in, recorder, "", null)).getMessage());
    }

    @Test
    void missingContentLengthReportsZeroTotal() throws Exception {
        stream = new MonitoringInputStream(new ByteArrayInputStream("hello".getBytes()), recorder, "", new TestRawResponse(null));
        stream.readAllBytes();

        assertEquals(5L, recorder.bytesWritten);
        assertEquals(0L, recorder.totalBytes);
    }

    @Test
    void emptyContentLengthReportsZeroTotal() throws Exception {
        TestRawResponse response = new TestRawResponse(null);
        response.getHeaders().add("Content-Length", "");
        stream = new MonitoringInputStream(new ByteArrayInputStream("hello".getBytes()), recorder, "", response);
        stream.readAllBytes();

        assertEquals(0L, recorder.totalBytes);
    }

    @Test
    void contentLengthHeaderIsCaseInsensitive() throws Exception {
        TestRawResponse response = new TestRawResponse(null);
        response.getHeaders().add("content-length", "5");
        stream = new MonitoringInputStream(new ByteArrayInputStream("hello".getBytes()), recorder, "", response);
        stream.readAllBytes();

        assertEquals(5L, recorder.totalBytes);
    }

    @Test
    void invalidContentLengthFailsConstruction() {
        TestRawResponse response = new TestRawResponse(null);
        response.getHeaders().add("Content-Length", "abc");

        assertThrows(NumberFormatException.class,
                () -> new MonitoringInputStream(new ByteArrayInputStream("hello".getBytes()), recorder, "", response));
    }

    @Test
    void contentLengthLargerThanIntIsSupported() throws Exception {
        TestRawResponse response = new TestRawResponse(null);
        response.getHeaders().add("Content-Length", "5000000000");
        stream = new MonitoringInputStream(new ByteArrayInputStream("hello".getBytes()), recorder, "", response);
        stream.read();

        assertEquals(5_000_000_000L, recorder.totalBytes);
    }

    @Test
    void zeroLengthReadStillNotifiesWithoutProgress() throws Exception {
        assertEquals(0, stream.read(new byte[5], 0, 0));

        assertEquals(1, recorder.calls);
        assertEquals(0L, recorder.bytesWritten);
    }

    @Test
    void readFailuresPropagateWithoutNotifying() {
        InputStream failing = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("boom");
            }
        };
        stream = new MonitoringInputStream(failing, recorder, "", rawResponse);

        assertThrows(IOException.class, () -> stream.read());
        assertThrows(IOException.class, () -> stream.read(new byte[2]));
        assertThrows(IOException.class, () -> stream.read(new byte[2], 0, 2));
        assertEquals(0, recorder.calls);
    }

    @Test
    void gzipContentTypeIsDecompressed() throws Exception {
        byte[] zipped = gzip("hello world");
        rawResponse.type = "GZIP";
        stream = new MonitoringInputStream(new ByteArrayInputStream(zipped), recorder, "", rawResponse);

        assertEquals("hello world", new String(stream.readAllBytes()));
        assertEquals(11L, recorder.bytesWritten);
    }

    @Test
    void gzipProgressCountsDecompressedBytesAgainstCompressedLength() throws Exception {
        byte[] zipped = gzip("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
        TestRawResponse response = new TestRawResponse(null);
        response.type = "gzip";
        response.getHeaders().add("Content-Length", String.valueOf(zipped.length));
        stream = new MonitoringInputStream(new ByteArrayInputStream(zipped), recorder, "", response);
        stream.readAllBytes();

        assertEquals(100L, recorder.bytesWritten);
        assertEquals((long) zipped.length, recorder.totalBytes);
        assertTrue(recorder.bytesWritten > recorder.totalBytes);
    }

    @Test
    void gzipMimeTypeIsNotDecompressed() throws Exception {
        byte[] zipped = gzip("hello");
        rawResponse.type = "application/gzip";
        stream = new MonitoringInputStream(new ByteArrayInputStream(zipped), recorder, "", rawResponse);

        assertArrayEquals(zipped, stream.readAllBytes());
    }

    @Test
    void contentEncodingHeaderDoesNotTriggerDecompression() throws Exception {
        byte[] zipped = gzip("hello");
        rawResponse.getHeaders().add("Content-Encoding", "gzip");
        stream = new MonitoringInputStream(new ByteArrayInputStream(zipped), recorder, "", rawResponse);

        assertArrayEquals(zipped, stream.readAllBytes());
    }

    @Test
    void gzipIsNotAppliedWhenNothingIsAvailableYet() throws Exception {
        byte[] zipped = gzip("hello");
        rawResponse.type = "gzip";
        InputStream lazy = new ByteArrayInputStream(zipped) {
            @Override
            public synchronized int available() {
                return 0;
            }
        };
        stream = new MonitoringInputStream(lazy, recorder, "", rawResponse);

        assertArrayEquals(zipped, stream.readAllBytes());
    }

    @Test
    void invalidGzipFailsConstruction() {
        rawResponse.type = "gzip";

        assertThrows(UnirestException.class,
                () -> new MonitoringInputStream(new ByteArrayInputStream("not gzip".getBytes()), recorder, "", rawResponse));
    }

    @Test
    void availableFailureIsWrapped() {
        InputStream broken = new InputStream() {
            @Override
            public int read() {
                return -1;
            }

            @Override
            public int available() throws IOException {
                throw new IOException("boom");
            }
        };

        UnirestException ex = assertThrows(UnirestException.class,
                () -> new MonitoringInputStream(broken, recorder, "", rawResponse));
        assertInstanceOf(IOException.class, ex.getCause());
    }

    @Test
    void skipDelegatesButIsNotCountedAsProgress() throws Exception {
        assertEquals(2, stream.skip(2));
        assertEquals(0, recorder.calls);

        assertEquals("llo", new String(stream.readAllBytes()));
        assertEquals(3L, recorder.bytesWritten);
    }

    @Test
    void markAndResetDelegate_reReadBytesAreCountedAgain() throws Exception {
        assertTrue(stream.markSupported());
        stream.mark(10);
        stream.read(new byte[3]);
        stream.reset();

        assertEquals("hello", new String(stream.readAllBytes()));
        assertEquals(8L, recorder.bytesWritten);
    }

    @Test
    void markSupportedDelegates() {
        InputStream noMark = new InputStream() {
            @Override
            public int read() {
                return -1;
            }
        };
        stream = new MonitoringInputStream(noMark, recorder, "", rawResponse);

        assertFalse(stream.markSupported());
        assertThrows(IOException.class, () -> stream.reset());
    }

    @Test
    void availableDelegates() throws Exception {
        assertEquals(5, stream.available());
        stream.read(new byte[2]);
        assertEquals(3, stream.available());
    }

    @Test
    void closeDelegatesAndDoesNotNotify() throws Exception {
        stream.read();
        stream.close();

        assertTrue(source.closed);
        assertEquals(1, recorder.calls);
    }

    private static byte[] gzip(String value) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream gz = new GZIPOutputStream(out)) {
            gz.write(value.getBytes(StandardCharsets.UTF_8));
        }
        return out.toByteArray();
    }

    public static String readStreamToString(InputStream inputStream) {
        Scanner scanner = new Scanner(inputStream).useDelimiter("\\A");
        StringBuilder stringBuilder = new StringBuilder();
        while (scanner.hasNext()) {
            stringBuilder.append(scanner.next());
        }
        return stringBuilder.toString();
    }

    private static class TrackingStream extends ByteArrayInputStream {
        private boolean closed;

        TrackingStream(byte[] buf) {
            super(buf);
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }

    public class RecordingMonitor implements ProgressMonitor {
        private final List<Long> progress = new ArrayList<>();
        private String field;
        private String fileName;
        private Long bytesWritten;
        private Long totalBytes;
        private int calls;

        @Override
        public void accept(String field, String fileName, Long bytesWritten, Long totalBytes) {
            calls++;
            this.field = field;
            this.fileName = fileName;
            this.bytesWritten = bytesWritten;
            this.totalBytes = totalBytes;
            this.progress.add(bytesWritten);
        }
    }
}
