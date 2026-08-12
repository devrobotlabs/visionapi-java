package io.visionapi;

/**
 * The API's error codes.
 *
 * <p>Every failure carries {@code {"error": {code, message, details?}}}, and {@code code} is
 * contract while {@code message} is prose that changes. Compare against these constants,
 * never against the message text.
 *
 * <p>They are constants rather than an enum on purpose: a code this version of the client
 * has not seen yet still arrives intact on {@link ApiException#code()}, which an enum would
 * turn into a parse failure.
 */
public final class ErrorCode {

    /** 400 — the call is malformed. Not retryable. */
    public static final String INVALID_REQUEST = "invalid_request";

    /** 401 — key missing, unknown or revoked. Not retryable. */
    public static final String INVALID_API_KEY = "invalid_api_key";

    /** 401 — no credentials at all. */
    public static final String UNAUTHORIZED = "unauthorized";

    /** 403 — not allowed. */
    public static final String FORBIDDEN = "forbidden";

    /** 403 — verify the address before creating API keys. */
    public static final String EMAIL_NOT_VERIFIED = "email_not_verified";

    /** 402 — {@code details.required} / {@code details.available}. Do not retry. */
    public static final String INSUFFICIENT_CREDITS = "insufficient_credits";

    /** 404 — wrong id, or not yours. */
    public static final String TASK_NOT_FOUND = "task_not_found";

    /** 404 — no saved schema by that name on this account. */
    public static final String SCHEMA_NOT_FOUND = "schema_not_found";

    /** 404 — generic. */
    public static final String NOT_FOUND = "not_found";

    /** 409 — name taken, or an idempotency key reused with a different payload. */
    public static final String CONFLICT = "conflict";

    /** 410 — past the 7-day window. Re-submit the file. */
    public static final String RESULT_EXPIRED = "result_expired";

    /** 413 — over 20 MB. */
    public static final String FILE_TOO_LARGE = "file_too_large";

    /** 413 — over 50 pages. */
    public static final String PAGE_LIMIT_EXCEEDED = "page_limit_exceeded";

    /** 415 — not a supported image or PDF. */
    public static final String UNSUPPORTED_TYPE = "unsupported_type";

    /** 422 — the PDF is encrypted. */
    public static final String PDF_ENCRYPTED = "pdf_encrypted";

    /** 422 — the {@code pages} expression does not name pages this file has. */
    public static final String INVALID_PAGE_SELECTION = "invalid_page_selection";

    /** 422 — the custom schema will not compile. Costs nothing. */
    public static final String INVALID_SCHEMA = "invalid_schema";

    /** 422 — a custom field name collides with a preset field. */
    public static final String SCHEMA_FIELD_CONFLICT = "schema_field_conflict";

    /** 422 — more than 5 questions. */
    public static final String TOO_MANY_QUESTIONS = "too_many_questions";

    /** 429 — sleep for {@code Retry-After}, then retry. */
    public static final String RATE_LIMITED = "rate_limited";

    /**
     * 429 — the account's concurrent async task cap is reached. Not retryable in the sense
     * {@link ApiException#isRetryable()} means: it clears when one of your own in-flight tasks
     * finishes, not on a timer, so sleeping would hold the slot you are waiting for.
     */
    public static final String TOO_MANY_TASKS = "too_many_tasks";

    /** 500 — {@code details.request_id} is the correlation id. Retry once. */
    public static final String INTERNAL_ERROR = "internal_error";

    /** 502 — the model provider failed after retries. Retry with backoff. */
    public static final String PROVIDER_ERROR = "provider_error";

    /** 504 — re-submit asynchronously. */
    public static final String SYNC_TIMEOUT = "sync_timeout";

    private ErrorCode() {
    }
}
