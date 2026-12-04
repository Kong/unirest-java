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

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Objects;

/**
 * An {@link InputStream} wrapper that reports download progress to a {@link ProgressMonitor}
 * as bytes are read from the underlying stream.
 *
 * <p>The total expected byte count is derived from the {@code Content-Length} header of the
 * {@link RawResponse}, or {@code 0} if the header is absent or empty.
 */
public class MonitoringInputStream extends InputStream {
    private final InputStream content;
    private final ProgressMonitor downloadMonitor;
    private final long totalSize;
    private final String fileName;
    private long byteCount = 0;
    private boolean progressReported;

    /**
     * Creates a new {@code MonitoringInputStream} using the file name from the target path.
     *
     * @param content the underlying response {@link InputStream} to wrap
     * @param downloadMonitor the {@link ProgressMonitor} to notify as bytes are read
     * @param target the target {@link Path} whose file name is passed to the monitor
     * @param rawResponse the {@link RawResponse} used to read the {@code Content-Length} header
     */
    public MonitoringInputStream(InputStream content, ProgressMonitor downloadMonitor, Path target, RawResponse rawResponse) {
        this(content, downloadMonitor, target.getFileName().toString(), rawResponse);
    }

    /**
     * Creates a new {@code MonitoringInputStream}.
     *
     * @param content the underlying response {@link InputStream} to wrap
     * @param downloadMonitor the {@link ProgressMonitor} to notify as bytes are read
     * @param fileName the file name passed to the monitor, or {@code null} if unavailable
     * @param rawResponse the {@link RawResponse} used to read the {@code Content-Length} header
     */
    public MonitoringInputStream(InputStream content, ProgressMonitor downloadMonitor, String fileName, RawResponse rawResponse) {
        Objects.requireNonNull(content, "Original InputStream is required");
        Objects.requireNonNull(downloadMonitor, "ProgressMonitor is required");
        Objects.requireNonNull(rawResponse, "RawResponse is required");

        // Content is expected to already be decoded by the RawResponse (see JavaResponse#getContent)
        this.content = content;
        this.downloadMonitor = downloadMonitor;
        this.fileName = fileName;
        this.totalSize = getBodySize(rawResponse);
    }

    private Long getBodySize(RawResponse r) {
        String header = r.getHeaders().getFirst("Content-Length");
        if (header != null && !header.isEmpty()) {
            return Long.valueOf(header);
        }
        return 0L;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Notifies the {@link ProgressMonitor} with the cumulative bytes read.
     */
    @Override
    public int read() throws IOException {
        int read = content.read();
        monitor(read == -1 ? -1 : 1);
        return read;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Notifies the {@link ProgressMonitor} with the cumulative bytes read.
     */
    @Override
    public int read(byte[] b) throws IOException {
        int read = content.read(b);
        monitor(read);
        return read;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Notifies the {@link ProgressMonitor} with the cumulative bytes read.
     */
    @Override
    public int read(byte[] b, int off, int len) throws IOException {
        int read = content.read(b, off, len);
        monitor(read);
        return read;
    }

    private void monitor(int bytesRead) {
        if (bytesRead == -1 && progressReported) {
            return;
        }
        byteCount += Math.max(0, bytesRead);
        progressReported = true;
        downloadMonitor.accept("body", fileName, byteCount, totalSize);
    }

    @Override
    public void close() throws IOException {
        content.close();
    }

    @Override
    public long skip(long n) throws IOException {
        return  content.skip(n);
    }

    @Override
    public int available() throws IOException {
        return content.available();
    }

    @Override
    public synchronized void mark(int readlimit) {
        content.mark(readlimit);
    }

    @Override
    public boolean markSupported() {
        return content.markSupported();
    }

    @Override
    public synchronized void reset() throws IOException {
        content.reset();
    }
}
