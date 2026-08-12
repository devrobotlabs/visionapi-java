package io.visionapi;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One extraction, described.
 *
 * <pre>{@code
 * AnalyzeRequest.builder()
 *     .file(Path.of("invoice.pdf"))
 *     .preset("invoice")
 *     .schema(Schema.of("machine_serial", "Serial number of the machine being invoiced"))
 *     .minConfidence(Confidence.MID)
 *     .build();
 * }</pre>
 */
public final class AnalyzeRequest {

    final FileSource source;
    final Map<String, Object> fields;
    final String idempotencyKey;
    final String webhookUrl;

    private AnalyzeRequest(Builder builder) {
        this.source = builder.source;
        this.fields = Map.copyOf(builder.fields);
        this.idempotencyKey = builder.idempotencyKey;
        this.webhookUrl = builder.webhookUrl;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** @see AnalyzeRequest */
    public static final class Builder {

        private FileSource source;
        private final Map<String, Object> fields = new LinkedHashMap<>();
        private String idempotencyKey;
        private String webhookUrl;

        /** The file. Exactly one source is required. */
        public Builder source(FileSource source) {
            this.source = source;
            return this;
        }

        /** Shorthand for {@code source(FileSource.of(path))}. */
        public Builder file(java.nio.file.Path path) {
            return source(FileSource.of(path));
        }

        /** Shorthand for {@code source(FileSource.of(path))}. */
        public Builder file(String path) {
            return source(FileSource.of(path));
        }

        /** Shorthand for {@code source(FileSource.ofUrl(url))}. */
        public Builder fileUrl(String url) {
            return source(FileSource.ofUrl(url));
        }

        /**
         * A catalog name, or {@code "auto"} to have the API classify the file first — which
         * is free, and reported back on {@link AnalyzeResponse#detection()}.
         */
        public Builder preset(String preset) {
            fields.put("preset", preset);
            return this;
        }

        /** Custom fields, alone or on top of a preset. */
        public Builder schema(Map<String, Object> schema) {
            fields.put("schema", schema);
            return this;
        }

        /**
         * A schema saved in the dashboard. Mutually exclusive with {@link #preset} and
         * {@link #schema}.
         */
        public Builder schemaName(String name) {
            fields.put("schema_name", name);
            return this;
        }

        /** PDF page selection, e.g. {@code "1-3,7"}. You pay for selected pages only. */
        public Builder pages(String pages) {
            fields.put("pages", pages);
            return this;
        }

        /** ISO 639-1 code, e.g. {@code "es"}. Auto-detected when unset. */
        public Builder languageHint(String language) {
            fields.put("language_hint", language);
            return this;
        }

        /** {@code "high"} renders pages at higher resolution. Same credit cost, slower. */
        public Builder detail(String detail) {
            fields.put("detail", detail);
            return this;
        }

        /** {@code "text"} returns raw OCR text; rejected if a preset or schema is also set. */
        public Builder output(String output) {
            fields.put("output", output);
            return this;
        }

        /** Adds the whole transcription alongside the result. */
        public Builder includeRawText(boolean include) {
            fields.put("include_raw_text", include);
            return this;
        }

        /** Fields below this level come back null, with their confidence preserved. */
        public Builder minConfidence(Confidence level) {
            fields.put("min_confidence", level.wire());
            return this;
        }

        /**
         * Where to deliver the result. Async submissions only; must be HTTPS and must not
         * resolve to a private address.
         */
        public Builder webhookUrl(String url) {
            this.webhookUrl = url;
            return this;
        }

        /**
         * Replays the stored response instead of charging again. The client generates one
         * per call; supply your own when the <em>caller</em> may retry, because a fresh
         * process generates a fresh key.
         */
        public Builder idempotencyKey(String key) {
            this.idempotencyKey = key;
            return this;
        }

        public AnalyzeRequest build() {
            if (fields.containsKey("schema_name") && (fields.containsKey("preset") || fields.containsKey("schema"))) {
                throw new UsageException("schemaName is mutually exclusive with preset and schema.");
            }
            if ("text".equals(fields.get("output"))
                    && (fields.containsKey("preset") || fields.containsKey("schema")
                            || fields.containsKey("schema_name"))) {
                throw new UsageException("output(\"text\") cannot be combined with a preset or a schema.");
            }
            return new AnalyzeRequest(this);
        }
    }
}
