package io.visionapi;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The body of a synchronous visual Q&amp;A request. */
public final class AskResponse {

    /**
     * One question's answer. Branch on {@link Answer#verdict()} rather than parsing
     * {@link Answer#answer()}.
     */
    public record Answer(String question, String answer, Verdict verdict, Confidence confidence) {
    }

    private final Map<String, Object> raw;

    AskResponse(Map<String, Object> raw) {
        this.raw = raw;
    }

    public String id() {
        return (String) raw.get("id");
    }

    /** Priced per image or per selected page — the questions themselves are free. */
    public int creditsUsed() {
        return Responses.intValue(raw.get("credits_used"));
    }

    public int creditsRemaining() {
        return Responses.intValue(raw.get("credits_remaining"));
    }

    public int pages() {
        return Responses.intValue(raw.get("pages"));
    }

    /** One per question, in the order asked. */
    public List<Answer> answers() {
        if (!(raw.get("answers") instanceof List<?> items)) {
            return List.of();
        }
        List<Answer> out = new ArrayList<>(items.size());
        for (Object item : items) {
            if (item instanceof Map<?, ?> map) {
                out.add(new Answer(
                        (String) map.get("question"),
                        (String) map.get("answer"),
                        Verdict.from(map.get("verdict")),
                        Confidence.from(map.get("confidence"))));
            }
        }
        return List.copyOf(out);
    }

    public Map<String, Object> raw() {
        return raw;
    }
}
