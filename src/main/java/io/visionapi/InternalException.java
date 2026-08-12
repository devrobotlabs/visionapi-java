package io.visionapi;

import java.net.http.HttpHeaders;
import java.util.Map;

/** 500 — quote {@link ApiException#requestId()} if you report it. Safe to retry once. */
public class InternalException extends ApiException {

    private static final long serialVersionUID = 1L;

    InternalException(int statusCode, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        super(statusCode, code, message, details, headers);
    }
}
