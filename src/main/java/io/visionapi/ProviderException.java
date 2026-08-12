package io.visionapi;

import java.net.http.HttpHeaders;
import java.util.Map;

/** 502 — the model provider failed after its own retries. Retry with backoff. */
public class ProviderException extends ApiException {

    private static final long serialVersionUID = 1L;

    ProviderException(int statusCode, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        super(statusCode, code, message, details, headers);
    }
}
