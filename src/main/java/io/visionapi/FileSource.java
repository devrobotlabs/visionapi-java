package io.visionapi;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * One of the four ways to name a file. Exactly one per request.
 *
 * <pre>{@code
 * FileSource.of(Path.of("invoice.pdf"))       // read from disk
 * FileSource.ofBytes("scan.png", bytes)       // bytes you already hold
 * FileSource.ofStream("scan.png", in)         // anything that reads
 * FileSource.ofUrl("https://…/invoice.pdf")   // the API fetches it
 * FileSource.ofBase64(encoded)                // base64, "data:" prefix optional
 * }</pre>
 *
 * <p>Local bytes go out as {@code multipart/form-data}; a URL or a base64 payload goes out
 * as JSON, which is smaller and avoids a pointless encode step. Both forms use identical
 * field names, so the endpoint cannot tell them apart.
 *
 * <p>The filename is cosmetic — the server detects the type from magic bytes and ignores
 * what we declare — but a sensible one makes multipart logs readable.
 */
public final class FileSource {

    enum Kind {
        BYTES,
        URL,
        BASE64
    }

    final Kind kind;
    final String filename;
    final byte[] bytes;
    final String value;

    private FileSource(Kind kind, String filename, byte[] bytes, String value) {
        this.kind = kind;
        this.filename = filename;
        this.bytes = bytes;
        this.value = value;
    }

    /** Reads a file from disk. */
    public static FileSource of(Path path) {
        try {
            return ofBytes(path.getFileName().toString(), Files.readAllBytes(path));
        } catch (IOException e) {
            throw new UsageException("Could not read file \"" + path + "\": " + e.getMessage());
        }
    }

    /** Reads a file from disk, by path. */
    public static FileSource of(String path) {
        if (path.regionMatches(true, 0, "http://", 0, 7) || path.regionMatches(true, 0, "https://", 0, 8)) {
            throw new UsageException(
                    "Pass a URL to FileSource.ofUrl(...), not FileSource.of(...), which reads from disk.");
        }
        return of(Path.of(path));
    }

    /** Uploads bytes you already hold. */
    public static FileSource ofBytes(String filename, byte[] bytes) {
        return new FileSource(Kind.BYTES, filename == null || filename.isEmpty() ? "upload" : filename, bytes, null);
    }

    /**
     * Uploads from any stream — an HTTP body, an S3 object, a decompressor.
     *
     * <p>The stream is read fully here, because a retry has to send the same bytes again.
     * For a file on disk prefer {@link #of(Path)}.
     */
    public static FileSource ofStream(String filename, InputStream stream) {
        try (stream) {
            return ofBytes(filename, stream.readAllBytes());
        } catch (IOException e) {
            throw new UsageException("Could not read the stream: " + e.getMessage());
        }
    }

    /** Has the API fetch a publicly reachable file itself. */
    public static FileSource ofUrl(String url) {
        return new FileSource(Kind.URL, null, null, url);
    }

    /** Sends base64-encoded bytes. A {@code data:…;base64,} prefix is accepted. */
    public static FileSource ofBase64(String encoded) {
        return new FileSource(Kind.BASE64, null, null, encoded);
    }

    String contentType() {
        String name = filename == null ? "" : filename.toLowerCase(java.util.Locale.ROOT);
        if (name.endsWith(".pdf")) {
            return "application/pdf";
        }
        if (name.endsWith(".png")) {
            return "image/png";
        }
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (name.endsWith(".webp")) {
            return "image/webp";
        }
        if (name.endsWith(".tif") || name.endsWith(".tiff")) {
            return "image/tiff";
        }
        return "application/octet-stream";
    }
}
