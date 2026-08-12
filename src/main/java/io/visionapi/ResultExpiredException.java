package io.visionapi;

import java.net.http.HttpHeaders;
import java.util.Map;

/**
 * 410 — past the 7-day result window. The metadata survives, the payload does not, so
 * re-submit the file.
 */
public class ResultExpiredException extends ApiException {

    private static final long serialVersionUID = 1L;

    ResultExpiredException(int statusCode, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        super(statusCode, code, message, details, headers);
    }
}
