package io.visionapi;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Webhook signature verification.
 *
 * <p>The delivery carries {@code X-Vision-Signature: t=<unix seconds>,v1=<hex hmac>}, where
 * the HMAC is {@code HMAC-SHA256(secret, "{t}.{raw body}")}. Two details are load-bearing:
 *
 * <ol>
 *   <li>The HMAC covers the <strong>exact bytes received</strong>. Verify before parsing,
 *       and never re-serialize the JSON first — a re-encode changes key order and
 *       whitespace, and the signature stops matching for reasons that look like a bug in
 *       this library.
 *   <li>After a secret rotation the header carries <strong>several</strong> {@code v1=}
 *       parts, one per valid secret, for a 24-hour grace period. This accepts the delivery
 *       if any of them matches.
 * </ol>
 *
 * <pre>{@code
 * byte[] body = request.getInputStream().readAllBytes();
 * Webhook.Event event;
 * try {
 *     event = Webhook.verify(body, request.getHeader("X-Vision-Signature"), secret);
 * } catch (WebhookSignatureException e) {
 *     response.setStatus(400);          // never parse an unverified body
 *     return;
 * }
 * response.setStatus(202);              // any 2xx is success — ack fast, work afterwards
 * }</pre>
 */
public final class Webhook {

    /** How far a delivery's timestamp may be from now. Stops a captured delivery being replayed. */
    public static final Duration DEFAULT_TOLERANCE = Duration.ofMinutes(5);

    /** A verified delivery. */
    public static final class Event {

        private final Map<String, Object> raw;

        Event(Map<String, Object> raw) {
            this.raw = raw;
        }

        /** {@code task.completed} or {@code task.failed}. */
        public String event() {
            return (String) raw.get("event");
        }

        public String taskId() {
            return (String) raw.get("task_id");
        }

        public TaskStatus status() {
            return TaskStatus.from(raw.get("status"));
        }

        public int creditsUsed() {
            return Responses.intValue(raw.get("credits_used"));
        }

        public Optional<Instant> createdAt() {
            if (raw.get("created_at") instanceof String s) {
                try {
                    return Optional.of(Instant.parse(s));
                } catch (RuntimeException ignored) {
                    return Optional.empty();
                }
            }
            return Optional.empty();
        }

        /** Whether this delivery reports a failure. A failed task costs 0 credits. */
        public boolean isFailure() {
            return "task.failed".equals(event());
        }

        /** The worker's error, on {@code task.failed}. */
        public Optional<Map<String, Object>> error() {
            return raw.get("error") instanceof Map<?, ?> map
                    ? Optional.of(ExtractionResult.cast(map))
                    : Optional.empty();
        }

        /**
         * The extraction, on a completed analyze task. The payload mirrors the sync
         * response, so the fields live one level in, under {@code result}.
         */
        public ExtractionResult result() {
            if (raw.get("result") instanceof Map<?, ?> payload) {
                return Responses.result(payload.get("result"));
            }
            return Responses.result(null);
        }

        /** The answers, on a completed ask task. */
        public List<AskResponse.Answer> answers() {
            if (raw.get("result") instanceof Map<?, ?> payload) {
                return new Task(ExtractionResult.cast(payload)).answers();
            }
            return List.of();
        }

        /** The delivery exactly as it arrived. */
        public Map<String, Object> raw() {
            return raw;
        }
    }

    /**
     * Verifies a delivery and returns its parsed payload.
     *
     * @param body      the bytes exactly as received, untouched
     * @param signature the {@code X-Vision-Signature} header
     * @param secret    from <a href="https://app.visionapi.io/dashboard/webhooks">the dashboard</a>
     * @throws WebhookSignatureException the delivery cannot be trusted
     */
    public static Event verify(byte[] body, String signature, String secret) {
        return verify(body, signature, secret, DEFAULT_TOLERANCE);
    }

    /**
     * Verifies a delivery with an explicit timestamp tolerance. Pass {@link Duration#ZERO}
     * to skip the timestamp check, which is only sensible in tests with a recorded delivery.
     */
    public static Event verify(byte[] body, String signature, String secret, Duration tolerance) {
        if (secret == null || secret.isEmpty()) {
            throw new WebhookSignatureException("No signing secret provided.");
        }
        if (signature == null || signature.isEmpty()) {
            throw new WebhookSignatureException("Missing X-Vision-Signature header.");
        }

        String timestamp = null;
        List<String> candidates = new ArrayList<>();
        for (String part : signature.split(",")) {
            String[] pair = part.trim().split("=", 2);
            if (pair.length != 2) {
                continue;
            }
            if ("t".equals(pair[0])) {
                timestamp = pair[1];
            } else if ("v1".equals(pair[0]) && !pair[1].isEmpty()) {
                candidates.add(pair[1]);
            }
        }

        if (timestamp == null || timestamp.isEmpty() || candidates.isEmpty()) {
            throw new WebhookSignatureException("Malformed X-Vision-Signature header.");
        }

        long sentAt;
        try {
            sentAt = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            throw new WebhookSignatureException("Malformed timestamp in X-Vision-Signature.");
        }

        if (!tolerance.isZero() && !tolerance.isNegative()) {
            long drift = Math.abs(Instant.now().getEpochSecond() - sentAt);
            if (drift > tolerance.toSeconds()) {
                throw new WebhookSignatureException("Delivery timestamp is " + drift
                        + "s away from now, outside the " + tolerance.toSeconds() + "s tolerance.");
            }
        }

        byte[] expected = hmac(secret, timestamp, body);

        // Rotation sends one v1= per valid secret. MessageDigest.isEqual is constant-time;
        // checking them all rather than stopping at the first match is the point.
        boolean matched = false;
        for (String candidate : candidates) {
            try {
                if (MessageDigest.isEqual(HexFormat.of().parseHex(candidate), expected)) {
                    matched = true;
                }
            } catch (IllegalArgumentException ignored) {
                // A malformed hex part cannot match; keep checking the others.
            }
        }
        if (!matched) {
            throw new WebhookSignatureException("Signature does not match the request body.");
        }

        try {
            Object parsed = Json.parse(new String(body, StandardCharsets.UTF_8));
            if (!(parsed instanceof Map<?, ?> map)) {
                throw new WebhookSignatureException("Delivery body is not a JSON object.");
            }
            return new Event(ExtractionResult.cast(map));
        } catch (RuntimeException e) {
            if (e instanceof WebhookSignatureException signatureError) {
                throw signatureError;
            }
            throw new WebhookSignatureException("Delivery body is not valid JSON.");
        }
    }

    private static byte[] hmac(String secret, String timestamp, byte[] body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            mac.update(body);
            return mac.doFinal();
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is unavailable", e);
        }
    }

    private Webhook() {
    }
}
