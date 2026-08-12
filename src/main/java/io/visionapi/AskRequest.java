package io.visionapi;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Up to 5 questions about one file.
 *
 * <pre>{@code
 * AskRequest.builder()
 *     .file(Path.of("photo.jpg"))
 *     .questions("Is there a dog in the image?", "How many people are visible?")
 *     .build();
 * }</pre>
 */
public final class AskRequest {

    final FileSource source;
    final Map<String, Object> fields;
    final String idempotencyKey;
    final String webhookUrl;

    private AskRequest(Builder builder) {
        this.source = builder.source;
        this.fields = Map.copyOf(builder.fields);
        this.idempotencyKey = builder.idempotencyKey;
        this.webhookUrl = builder.webhookUrl;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** @see AskRequest */
    public static final class Builder {

        private FileSource source;
        private final Map<String, Object> fields = new LinkedHashMap<>();
        private String idempotencyKey;
        private String webhookUrl;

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

        /** At most 5. The questions themselves are free. */
        public Builder questions(String... questions) {
            fields.put("questions", List.of(questions));
            return this;
        }

        /** At most 5. The questions themselves are free. */
        public Builder questions(List<String> questions) {
            fields.put("questions", List.copyOf(questions));
            return this;
        }

        public Builder pages(String pages) {
            fields.put("pages", pages);
            return this;
        }

        public Builder languageHint(String language) {
            fields.put("language_hint", language);
            return this;
        }

        public Builder detail(String detail) {
            fields.put("detail", detail);
            return this;
        }

        public Builder webhookUrl(String url) {
            this.webhookUrl = url;
            return this;
        }

        public Builder idempotencyKey(String key) {
            this.idempotencyKey = key;
            return this;
        }

        @SuppressWarnings("unchecked")
        public AskRequest build() {
            Object questions = fields.get("questions");
            List<String> list = questions instanceof List<?> items ? (List<String>) items : List.of();
            if (list.isEmpty()) {
                throw new UsageException("Provide at least one question.");
            }
            if (list.size() > 5) {
                throw new UsageException("At most 5 questions per request — received " + list.size() + ".");
            }
            return new AskRequest(this);
        }
    }
}
