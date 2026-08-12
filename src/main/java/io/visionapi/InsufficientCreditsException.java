package io.visionapi;

import java.net.http.HttpHeaders;
import java.util.Map;
import java.util.OptionalInt;

/**
 * 402 — the account does not hold enough credits.
 *
 * <p>Never retried by the client: the balance cannot change as a result of retrying.
 */
public class InsufficientCreditsException extends ApiException {

    private static final long serialVersionUID = 1L;

    InsufficientCreditsException(
            int statusCode, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        super(statusCode, code, message, details, headers);
    }

    /** The credit cost of the request that was refused. */
    public OptionalInt required() {
        return intDetail("required");
    }

    /** The balance at the time of the refusal. */
    public OptionalInt available() {
        return intDetail("available");
    }

    private OptionalInt intDetail(String key) {
        Object value = details().get(key);
        return value instanceof Number number ? OptionalInt.of(number.intValue()) : OptionalInt.empty();
    }
}
