package io.visionapi;

import java.net.http.HttpHeaders;
import java.util.Map;
import java.util.Optional;

/**
 * A structured failure from the API.
 *
 * <p>Every failure carries the same envelope — {@code {"error": {code, message, details?}}}
 * — and {@link #code()} is contract while the message is prose that changes. Catch the
 * subclass you mean, or switch on the code; never branch on the message text.
 */
public class ApiException extends VisionException {

    private static final long serialVersionUID = 1L;

    private final int statusCode;
    private final String code;
    private final transient Map<String, Object> details;
    private final transient HttpHeaders headers;

    ApiException(int statusCode, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        super(code + ": " + message);
        this.statusCode = statusCode;
        this.code = code;
        this.details = details == null ? Map.of() : Map.copyOf(details);
        this.headers = headers;
    }

    /** The HTTP status. */
    public int statusCode() {
        return statusCode;
    }

    /** The stable machine-readable value from the envelope. See {@link ErrorCode}. */
    public String code() {
        return code;
    }

    /**
     * Whatever the endpoint attached: {@code required}/{@code available} on 402,
     * {@code request_id} on 500, {@code max_pages} on 413.
     */
    public Map<String, Object> details() {
        return details;
    }

    /** The response headers, for {@code Retry-After} and anything else you need raw. */
    public HttpHeaders headers() {
        return headers;
    }

    /** The correlation id, when one was returned. Quote it in support requests. */
    public Optional<String> requestId() {
        Object fromDetails = details.get("request_id");
        if (fromDetails instanceof String id) {
            return Optional.of(id);
        }
        return headers == null ? Optional.empty() : headers.firstValue("x-request-id");
    }

    /**
     * Whether the identical call could plausibly succeed on a second attempt. False for
     * every input error, and for {@code insufficient_credits} — no amount of retrying
     * changes a balance.
     */
    public boolean isRetryable() {
        return ErrorCode.RATE_LIMITED.equals(code)
                || ErrorCode.INTERNAL_ERROR.equals(code)
                || ErrorCode.PROVIDER_ERROR.equals(code);
    }
}
