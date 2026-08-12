package io.visionapi;

import java.net.http.HttpHeaders;
import java.util.Map;

/** 413 — over 20 MB or over 50 pages. Split the input. */
public class PayloadTooLargeException extends ApiException {

    private static final long serialVersionUID = 1L;

    PayloadTooLargeException(int statusCode, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        super(statusCode, code, message, details, headers);
    }
}
