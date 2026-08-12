package io.visionapi;

import java.net.http.HttpHeaders;
import java.util.Map;

/** 415 — the magic-byte check failed. Accepted: JPEG, PNG, WebP, TIFF, PDF. */
public class UnsupportedTypeException extends ApiException {

    private static final long serialVersionUID = 1L;

    UnsupportedTypeException(int statusCode, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        super(statusCode, code, message, details, headers);
    }
}
