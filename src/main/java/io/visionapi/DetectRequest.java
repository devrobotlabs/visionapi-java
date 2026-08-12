package io.visionapi;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One classification request: what is this file, without paying to extract it.
 *
 * <p>{@code pages}, {@code async} and {@code webhookUrl} do not apply — detection is
 * synchronous and always reads page 1 — so this builder does not offer them.
 */
public final class DetectRequest {

    final FileSource source;
    final Map<String, Object> fields;
    final String idempotencyKey;

    private DetectRequest(Builder builder) {
        this.source = builder.source;
        this.fields = Map.copyOf(builder.fields);
        this.idempotencyKey = builder.idempotencyKey;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** @see DetectRequest */
    public static final class Builder {

        private FileSource source;
        private final Map<String, Object> fields = new LinkedHashMap<>();
        private String idempotencyKey;

        public Builder source(FileSource source) {
            this.source = source;
            return this;
        }

        public Builder file(java.nio.file.Path path) {
            return source(FileSource.of(path));
        }

        public Builder file(String path) {
            return source(FileSource.of(path));
        }

        public Builder fileUrl(String url) {
            return source(FileSource.ofUrl(url));
        }

        /** {@code "high"} renders page 1 at higher resolution. */
        public Builder detail(String detail) {
            fields.put("detail", detail);
            return this;
        }

        public Builder idempotencyKey(String key) {
            this.idempotencyKey = key;
            return this;
        }

        public DetectRequest build() {
            return new DetectRequest(this);
        }
    }
}
