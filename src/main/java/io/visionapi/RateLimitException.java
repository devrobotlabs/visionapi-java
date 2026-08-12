package io.visionapi;

import java.net.http.HttpHeaders;
import java.time.Duration;
import java.util.Map;

/** 429 — sleep for {@link #retryAfter()}. Do not invent a backoff. */
public class RateLimitException extends ApiException {

    private static final long serialVersionUID = 1L;

    RateLimitException(int statusCode, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        super(statusCode, code, message, details, headers);
    }

    /**
     * The server's own number. Honor it rather than guessing; {@link Duration#ZERO} when
     * the response carried none.
     */
    public Duration retryAfter() {
        HttpHeaders headers = headers();
        if (headers != null) {
            var header = headers.firstValue("retry-after");
            if (header.isPresent()) {
                try {
                    double seconds = Double.parseDouble(header.get());
                    if (seconds > 0) {
                        return Duration.ofMillis((long) (seconds * 1000));
                    }
                } catch (NumberFormatException ignored) {
                    // Fall through to the details field.
                }
            }
        }
        if (details().get("retry_after") instanceof Number number && number.doubleValue() > 0) {
            return Duration.ofMillis((long) (number.doubleValue() * 1000));
        }
        return Duration.ZERO;
    }
}
