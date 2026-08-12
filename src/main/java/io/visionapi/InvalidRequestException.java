package io.visionapi;

import java.net.http.HttpHeaders;
import java.util.Map;

/** 400 — the call is malformed. Fix it; retrying will not help. */
public class InvalidRequestException extends ApiException {

    private static final long serialVersionUID = 1L;

    InvalidRequestException(int statusCode, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        super(statusCode, code, message, details, headers);
    }
}
