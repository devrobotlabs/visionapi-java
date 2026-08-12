package io.visionapi;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * An async job's status and, once finished, its result.
 *
 * <p>Results stay retrievable for 7 days; after that {@link VisionApi#getTask} throws a
 * {@link ResultExpiredException} — the metadata survives, the payload does not.
 */
public final class Task {

    private final Map<String, Object> raw;

    Task(Map<String, Object> raw) {
        this.raw = raw;
    }

    public String taskId() {
        return (String) raw.get("task_id");
    }

    public TaskStatus status() {
        return TaskStatus.from(raw.get("status"));
    }

    /** {@code analyze} or {@code ask}. */
    public String endpoint() {
        return (String) raw.get("endpoint");
    }

    public Optional<Instant> createdAt() {
        return instant("created_at");
    }

    public Optional<Instant> startedAt() {
        return instant("started_at");
    }

    public Optional<Instant> completedAt() {
        return instant("completed_at");
    }

    /** When the payload is purged. Metadata outlives it. */
    public Optional<Instant> expiresAt() {
        return instant("expires_at");
    }

    /** Set while the task is queued or processing. */
    public int creditsReserved() {
        return Responses.intValue(raw.get("credits_reserved"));
    }

    /** Set once it settles — 0 on failure, because a failed task costs nothing. */
    public int creditsUsed() {
        return Responses.intValue(raw.get("credits_used"));
    }

    /** The extraction, on a completed analyze task. */
    public ExtractionResult result() {
        return Responses.result(raw.get("result"));
    }

    /** The answers, on a completed ask task. */
    public List<AskResponse.Answer> answers() {
        if (!(raw.get("answers") instanceof List<?> items)) {
            return List.of();
        }
        List<AskResponse.Answer> out = new ArrayList<>(items.size());
        for (Object item : items) {
            if (item instanceof Map<?, ?> map) {
                out.add(new AskResponse.Answer(
                        (String) map.get("question"),
                        (String) map.get("answer"),
                        Verdict.from(map.get("verdict")),
                        Confidence.from(map.get("confidence"))));
            }
        }
        return List.copyOf(out);
    }

    public Optional<String> text() {
        return Optional.ofNullable((String) raw.get("text"));
    }

    public Optional<String> fullText() {
        return Optional.ofNullable((String) raw.get("full_text"));
    }

    public int pages() {
        return Responses.intValue(raw.get("pages"));
    }

    public Optional<String> preset() {
        return Optional.ofNullable((String) raw.get("preset"));
    }

    public Optional<Detection> detection() {
        return Responses.detection(raw.get("detection"));
    }

    /** The worker's error, when {@link #status()} is {@link TaskStatus#FAILED}. */
    public Optional<Map<String, Object>> error() {
        return raw.get("error") instanceof Map<?, ?> map
                ? Optional.of(ExtractionResult.cast(map))
                : Optional.empty();
    }

    public Map<String, Object> raw() {
        return raw;
    }

    private Optional<Instant> instant(String key) {
        if (raw.get(key) instanceof String s && !s.isEmpty()) {
            try {
                return Optional.of(Instant.parse(s));
            } catch (RuntimeException e) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }
}
