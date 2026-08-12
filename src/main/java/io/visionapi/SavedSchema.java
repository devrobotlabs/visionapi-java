package io.visionapi;

import java.util.Map;

/** A preset + custom-field combination stored under a name. */
public final class SavedSchema {

    private final Map<String, Object> raw;

    SavedSchema(Map<String, Object> raw) {
        this.raw = raw;
    }

    /** Use this as {@code AnalyzeRequest.builder().schemaName(...)}. */
    public String name() {
        return (String) raw.get("name");
    }

    /** The stored {@code {preset?, schema?}} definition. */
    @SuppressWarnings("unchecked")
    public Map<String, Object> definition() {
        return raw.get("definition") instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    public Map<String, Object> raw() {
        return raw;
    }
}
