package io.visionapi;

import java.net.http.HttpHeaders;
import java.util.Map;

/**
 * 401 — the key is missing, unknown or revoked. Create one at
 * <a href="https://app.visionapi.io/dashboard/keys">the dashboard</a>.
 */
public class AuthenticationException extends ApiException {

    private static final long serialVersionUID = 1L;

    AuthenticationException(int statusCode, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        super(statusCode, code, message, details, headers);
    }
}
