package io.visionapi;

import java.net.http.HttpHeaders;
import java.util.Map;

/**
 * 409 — a saved-schema name is taken, or an {@code Idempotency-Key} was reused with a
 * different payload (or its first request is still in flight).
 */
public class ConflictException extends ApiException {

    private static final long serialVersionUID = 1L;

    ConflictException(int statusCode, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        super(statusCode, code, message, details, headers);
    }
}
