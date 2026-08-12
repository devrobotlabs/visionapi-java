package io.visionapi;

import java.util.List;
import java.util.Map;

/**
 * The presets that could handle a file, ranked. Nothing is extracted.
 *
 * <p>Metered at 1 credit per 10 calls whatever the page count, because detection only ever
 * reads page 1 — so nine calls out of ten report {@link #creditsUsed()} 0.
 */
public final class DetectResponse {

    private final Map<String, Object> raw;

    DetectResponse(Map<String, Object> raw) {
        this.raw = raw;
    }

    public String id() {
        return (String) raw.get("id");
    }

    /** 0 on nine calls out of ten; the credit comes off the tenth. */
    public int creditsUsed() {
        return Responses.intValue(raw.get("credits_used"));
    }

    public int creditsRemaining() {
        return Responses.intValue(raw.get("credits_remaining"));
    }

    public Modality modality() {
        return Modality.from(raw.get("modality"));
    }

    /**
     * What {@code preset("auto")} would have run on this file. The same classifier decides
     * both, so you can probe first and trust the answer.
     */
    public String recommended() {
        return (String) raw.get("recommended");
    }

    /**
     * True when {@link #recommended()} differs from {@code detections().get(0)} because
     * nothing was confident enough. Treat that as "shape unknown", not as a match.
     */
    public boolean isFallback() {
        return Boolean.TRUE.equals(raw.get("fallback"));
    }

    /** The raw ranking, best first, with no fallback substitution applied. */
    public List<Detection.Candidate> detections() {
        return Detection.candidates(raw.get("detections"));
    }

    public Map<String, Object> raw() {
        return raw;
    }
}
