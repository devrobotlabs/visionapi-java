package io.visionapi;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * One page of usage history, newest first.
 *
 * <p>Metadata only — the file and the extracted values are never kept.
 */
public final class RequestPage {

    /** One line of history. */
    public record Record(
            String id,
            String endpoint,
            String mode,
            String source,
            int pages,
            String preset,
            int creditsUsed,
            String status,
            String errorCode,
            Integer latencyMs,
            Instant createdAt) {
    }

    private final Map<String, Object> raw;

    RequestPage(Map<String, Object> raw) {
        this.raw = raw;
    }

    public List<Record> data() {
        if (!(raw.get("data") instanceof List<?> items)) {
            return List.of();
        }
        List<Record> out = new ArrayList<>(items.size());
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> map)) {
                continue;
            }
            Instant createdAt = null;
            if (map.get("created_at") instanceof String s) {
                try {
                    createdAt = Instant.parse(s);
                } catch (RuntimeException ignored) {
                    // A malformed timestamp is not worth failing a page over.
                }
            }
            out.add(new Record(
                    (String) map.get("id"),
                    (String) map.get("endpoint"),
                    (String) map.get("mode"),
                    (String) map.get("source"),
                    Responses.intValue(map.get("pages")),
                    (String) map.get("preset"),
                    Responses.intValue(map.get("credits_used")),
                    (String) map.get("status"),
                    (String) map.get("error_code"),
                    map.get("latency_ms") instanceof Number n ? n.intValue() : null,
                    createdAt));
        }
        return List.copyOf(out);
    }

    /** Pass this back as the cursor for the next page. Empty on the last page. */
    public Optional<String> nextCursor() {
        return Optional.ofNullable((String) raw.get("next_cursor"));
    }

    public Map<String, Object> raw() {
        return raw;
    }
}
