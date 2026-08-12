package io.visionapi;

import java.net.http.HttpHeaders;
import java.util.Map;

/** 403 — {@code forbidden} or {@code email_not_verified}. */
public class PermissionDeniedException extends ApiException {

    private static final long serialVersionUID = 1L;

    PermissionDeniedException(int statusCode, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        super(statusCode, code, message, details, headers);
    }
}
