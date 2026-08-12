package io.visionapi;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * What the classifier decided a file was. Present on an analyze response only when the
 * request used {@code preset("auto")}.
 */
public final class Detection {

    /** One entry of the ranking. */
    public record Candidate(String preset, Confidence confidence, String reason) {
    }

    private final String preset;
    private final Modality modality;
    private final Confidence confidence;
    private final boolean fallback;
    private final List<Candidate> alternatives;

    Detection(Map<String, Object> raw) {
        this.preset = (String) raw.get("preset");
        this.modality = Modality.from(raw.get("modality"));
        this.confidence = Confidence.from(raw.get("confidence"));
        this.fallback = Boolean.TRUE.equals(raw.get("fallback"));
        this.alternatives = candidates(raw.get("alternatives"));
    }

    static List<Candidate> candidates(Object node) {
        if (!(node instanceof List<?> items)) {
            return List.of();
        }
        List<Candidate> out = new ArrayList<>(items.size());
        for (Object item : items) {
            if (item instanceof Map<?, ?> map) {
                out.add(new Candidate(
                        (String) map.get("preset"),
                        Confidence.from(map.get("confidence")),
                        (String) map.get("reason")));
            }
        }
        return List.copyOf(out);
    }

    /** The preset that ran. */
    public String preset() {
        return preset;
    }

    public Modality modality() {
        return modality;
    }

    public Confidence confidence() {
        return confidence;
    }

    /**
     * True when nothing matched confidently and the generic {@code document}/{@code image}
     * preset ran instead. Treat that as "shape unknown", not as a match.
     */
    public boolean isFallback() {
        return fallback;
    }

    /**
     * The rest of the ranking, best first. Never contains the preset that ran; on a fallback
     * it is where the rejected guess went, which is how you tell "we saw an invoice but
     * weren't sure" from "we saw nothing". Always present, sometimes empty.
     */
    public List<Candidate> alternatives() {
        return alternatives;
    }
}
