package io.visionapi;

import java.net.http.HttpHeaders;
import java.util.Map;

/**
 * 422 — semantically invalid input: a bad page range, an encrypted PDF, a schema that will
 * not compile, too many questions.
 */
public class UnprocessableException extends ApiException {

    private static final long serialVersionUID = 1L;

    UnprocessableException(int statusCode, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        super(statusCode, code, message, details, headers);
    }
}
