package io.visionapi;

import java.net.http.HttpHeaders;
import java.util.Map;

/**
 * 504 — processing passed the 60 s synchronous limit.
 *
 * <p>Retrying synchronously will time out again. Re-submit through
 * {@link VisionApi#analyzeAsync} — that is what {@code details.suggestion} means by
 * {@code "async"}.
 */
public class SyncTimeoutException extends ApiException {

    private static final long serialVersionUID = 1L;

    SyncTimeoutException(int statusCode, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        super(statusCode, code, message, details, headers);
    }
}
