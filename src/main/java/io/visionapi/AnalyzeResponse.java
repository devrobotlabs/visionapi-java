package io.visionapi;

import java.util.Map;
import java.util.Optional;

/** The body of a synchronous extraction. */
public final class AnalyzeResponse {

    private final Map<String, Object> raw;

    AnalyzeResponse(Map<String, Object> raw) {
        this.raw = raw;
    }

    /** The request id, e.g. {@code req_8f2k1}. */
    public String id() {
        return (String) raw.get("id");
    }

    /** 1 per image, 1 per selected PDF page. A failure would have thrown, and costs 0. */
    public int creditsUsed() {
        return Responses.intValue(raw.get("credits_used"));
    }

    public int creditsRemaining() {
        return Responses.intValue(raw.get("credits_remaining"));
    }

    /** How many pages were actually processed. */
    public int pages() {
        return Responses.intValue(raw.get("pages"));
    }

    /** The preset that ran, if any. */
    public Optional<String> preset() {
        return Optional.ofNullable((String) raw.get("preset"));
    }

    /** The saved schema that ran, if the request used one. */
    public Optional<String> schemaName() {
        return Optional.ofNullable((String) raw.get("schema_name"));
    }

    /** The extraction. Empty when the request asked for {@code output("text")}. */
    public ExtractionResult result() {
        return Responses.result(raw.get("result"));
    }

    /** Set only when the request asked for {@code output("text")}. */
    public Optional<String> text() {
        return Optional.ofNullable((String) raw.get("text"));
    }

    /** The whole transcription. Set only with {@code includeRawText(true)}. */
    public Optional<String> fullText() {
        return Optional.ofNullable((String) raw.get("full_text"));
    }

    /** Set only under {@code preset("auto")}. */
    public Optional<Detection> detection() {
        return Responses.detection(raw.get("detection"));
    }

    /** The response exactly as it arrived. */
    public Map<String, Object> raw() {
        return raw;
    }
}
