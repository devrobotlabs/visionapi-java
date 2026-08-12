package io.visionapi;

import java.net.http.HttpHeaders;
import java.util.Map;

/** 404 — wrong id, or it belongs to another account. */
public class NotFoundException extends ApiException {

    private static final long serialVersionUID = 1L;

    NotFoundException(int statusCode, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        super(statusCode, code, message, details, headers);
    }
}
