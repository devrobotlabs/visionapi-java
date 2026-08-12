package io.visionapi;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * The Vision API client — credit-based OCR and visual intelligence.
 *
 * <p>Send an image or a PDF, describe the fields you want in plain language, and get
 * structured JSON back with a confidence level on every value.
 *
 * <pre>{@code
 * VisionApi vision = VisionApi.create();               // reads $VISION_API_KEY
 *
 * AnalyzeResponse res = vision.analyze(AnalyzeRequest.builder()
 *         .file(Path.of("invoice.pdf"))
 *         .preset("invoice")
 *         .build());
 *
 * res.result().field("invoice_id").asString().orElse("(none)");
 * res.result().field("total").asDouble().orElse(0);
 * }</pre>
 *
 * <p>Costs 1 credit per image and 1 per selected PDF page. Failures cost nothing — the
 * reservation is released in full on any non-2xx, so there is no compensating logic to
 * write.
 *
 * <p>Instances are immutable and safe to share across threads.
 *
 * @see <a href="https://docs.visionapi.io">Documentation</a>
 * @see <a href="https://app.visionapi.io/dashboard/keys">API keys</a>
 */
public final class VisionApi {

    /** The public API. Override it for a self-hosted deployment. */
    public static final String DEFAULT_BASE_URL = "https://api.visionapi.io";

    /** Reported in the User-Agent so support can tell client versions apart. */
    public static final String VERSION = "1.0.0";

    private static final List<Integer> RETRYABLE_STATUS = List.of(429, 500, 502, 503);

    private final String apiKey;
    private final String baseUrl;
    private final HttpClient httpClient;
    private final Duration timeout;
    private final int maxRetries;
    private final boolean autoIdempotency;
    private final Map<String, String> headers;
    private final String userAgent;

    private VisionApi(Builder builder) {
        this.apiKey = builder.apiKey;
        this.baseUrl = builder.baseUrl;
        this.httpClient = builder.httpClient != null
                ? builder.httpClient
                : HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).build();
        this.timeout = builder.timeout;
        this.maxRetries = builder.maxRetries;
        this.autoIdempotency = builder.autoIdempotency;
        this.headers = Map.copyOf(builder.headers);
        this.userAgent = "visionapi-java/" + VERSION + " java/" + System.getProperty("java.version");
    }

    /** A client reading its key from {@code $VISION_API_KEY}. */
    public static VisionApi create() {
        return builder().build();
    }

    /** A client with an explicit key. */
    public static VisionApi create(String apiKey) {
        return builder().apiKey(apiKey).build();
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Configures a {@link VisionApi}. */
    public static final class Builder {

        private String apiKey = System.getenv("VISION_API_KEY");
        private String baseUrl = Optional.ofNullable(System.getenv("VISION_API_URL")).orElse(DEFAULT_BASE_URL);
        private HttpClient httpClient;
        private Duration timeout = Duration.ofSeconds(120);
        private int maxRetries = 3;
        private boolean autoIdempotency = true;
        private final Map<String, String> headers = new LinkedHashMap<>();

        /**
         * Your secret key. There is no publishable key and no test mode — this is a live
         * spending credential, so keep it server-side.
         */
        public Builder apiKey(String apiKey) {
            this.apiKey = apiKey;
            return this;
        }

        public Builder baseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
            return this;
        }

        /** Swap the transport — your own executor, proxy, or connection settings. */
        public Builder httpClient(HttpClient httpClient) {
            this.httpClient = httpClient;
            return this;
        }

        /**
         * Per-request deadline, default 120 s. The server kills a synchronous request at
         * 60 s, so anything above that only covers upload time on a slow link.
         */
        public Builder timeout(Duration timeout) {
            this.timeout = timeout;
            return this;
        }

        /**
         * How many times a <em>retryable</em> failure — 429, 500, 502 and network errors —
         * is retried. Input errors and {@code insufficient_credits} are never retried.
         */
        public Builder maxRetries(int maxRetries) {
            this.maxRetries = maxRetries;
            return this;
        }

        /**
         * Whether to generate an {@code Idempotency-Key} for every billable POST that does
         * not carry one, so a retried upload replays the first response instead of paying
         * twice. Default true.
         */
        public Builder autoIdempotency(boolean autoIdempotency) {
            this.autoIdempotency = autoIdempotency;
            return this;
        }

        /** A header sent on every request — a proxy token, a tracing id. */
        public Builder header(String name, String value) {
            headers.put(name, value);
            return this;
        }

        public VisionApi build() {
            if (apiKey == null || apiKey.isBlank()) {
                throw new UsageException("No API key: pass VisionApi.create(key) or set VISION_API_KEY "
                        + "(create one at https://app.visionapi.io/dashboard/keys)");
            }
            baseUrl = baseUrl.replaceAll("/+$", "");
            return new VisionApi(this);
        }
    }

    /* ------------------------------------------------------------ extraction */

    /**
     * Extracts structured data from one image or PDF and waits for the answer.
     *
     * <p>Anything that might run past 60 s belongs on {@link #analyzeAsync} instead — a
     * synchronous request that passes the limit comes back as a
     * {@link SyncTimeoutException}.
     */
    public AnalyzeResponse analyze(AnalyzeRequest request) {
        return new AnalyzeResponse(submit("/v1/analyze", request.source, request.fields, request.idempotencyKey));
    }

    /**
     * Submits an extraction to the queue and returns as soon as it is accepted.
     *
     * <p>Use it for long PDFs, {@code detail("high")}, or any batch you do not want to hold
     * a connection open for. Poll with {@link #waitForTask}, or set
     * {@link AnalyzeRequest.Builder#webhookUrl} and let the result come to you.
     */
    public TaskRef analyzeAsync(AnalyzeRequest request) {
        Map<String, Object> fields = new LinkedHashMap<>(request.fields);
        fields.put("async", true);
        if (request.webhookUrl != null) {
            fields.put("webhook_url", request.webhookUrl);
        }
        return new TaskRef(submit("/v1/analyze", request.source, fields, request.idempotencyKey));
    }

    /** {@link #analyzeAsync} followed by {@link #waitForTask} — what most batch jobs want. */
    public Task analyzeAndWait(AnalyzeRequest request) {
        return waitForTask(analyzeAsync(request).taskId(), WaitOptions.defaults());
    }

    /** {@link #analyzeAsync} followed by {@link #waitForTask}, with polling configured. */
    public Task analyzeAndWait(AnalyzeRequest request, WaitOptions options) {
        return waitForTask(analyzeAsync(request).taskId(), options);
    }

    /**
     * Asks up to 5 questions about one file.
     *
     * <p>Priced exactly like an extraction — per image or per selected page — and the
     * questions themselves are free.
     */
    public AskResponse ask(AskRequest request) {
        return new AskResponse(submit("/v1/ask", request.source, request.fields, request.idempotencyKey));
    }

    /** Queues an {@link #ask} instead of waiting for it. */
    public TaskRef askAsync(AskRequest request) {
        Map<String, Object> fields = new LinkedHashMap<>(request.fields);
        fields.put("async", true);
        if (request.webhookUrl != null) {
            fields.put("webhook_url", request.webhookUrl);
        }
        return new TaskRef(submit("/v1/ask", request.source, fields, request.idempotencyKey));
    }

    /**
     * Identifies what a file is without paying to extract it.
     *
     * <p>Metered at 1 credit per 10 calls whatever the page count, because detection only
     * ever reads page 1. {@link DetectResponse#recommended()} is exactly what
     * {@code preset("auto")} would have run, so you can probe first and trust the answer.
     *
     * <p>Reach for it when the <em>type</em> is the decision (routing a mixed inbox,
     * refusing to spend on a 40-page PDF sight unseen); reach for {@code preset("auto")}
     * when you want the data and do not care which preset produced it.
     */
    public DetectResponse detect(DetectRequest request) {
        return new DetectResponse(submit("/v1/detect", request.source, request.fields, request.idempotencyKey));
    }

    /* ----------------------------------------------------------------- tasks */

    /** Status and, once finished, the result of an async task. */
    public Task getTask(String taskId) {
        return new Task(request("GET", "/v1/tasks/" + encode(taskId), null, null, null, false, true));
    }

    /**
     * Polls until the task leaves queued/processing, then returns it.
     *
     * @throws TaskFailedException  the worker could not process the file — costs 0 credits
     * @throws TaskTimeoutException the deadline passed; the task keeps running, so the id
     *                              is still worth polling later
     */
    public Task waitForTask(String taskId, WaitOptions options) {
        long deadline = System.nanoTime() + options.maxWait().toNanos();

        while (true) {
            Task task = getTask(taskId);
            if (task.status() == TaskStatus.COMPLETED) {
                return task;
            }
            if (task.status() == TaskStatus.FAILED) {
                if (!options.throwOnFailure()) {
                    return task;
                }
                Map<String, Object> error = task.error().orElse(Map.of());
                throw new TaskFailedException(
                        taskId,
                        String.valueOf(error.getOrDefault("code", "unknown")),
                        String.valueOf(error.getOrDefault("message", "no detail")),
                        error.get("details") instanceof Map<?, ?> details
                                ? ExtractionResult.cast(details)
                                : Map.of());
            }
            if (System.nanoTime() + options.pollInterval().toNanos() > deadline) {
                throw new TaskTimeoutException(taskId, options.maxWait());
            }
            Consumer<Task> onPoll = options.onPoll();
            if (onPoll != null) {
                onPoll.accept(task);
            }
            sleep(options.pollInterval());
        }
    }

    /** Polls with the defaults: every 2 s, for up to 10 minutes. */
    public Task waitForTask(String taskId) {
        return waitForTask(taskId, WaitOptions.defaults());
    }

    /* -------------------------------------------------------- account & catalog */

    /** The balance and its per-bucket breakdown. */
    public Credits credits() {
        return new Credits(request("GET", "/v1/credits", null, null, null, false, true));
    }

    /**
     * One page of usage history, newest first. Metadata only — the file and the extracted
     * values are never kept.
     *
     * @param limit  1–100; 25 when null
     * @param cursor the previous page's {@link RequestPage#nextCursor()}, or null to start
     */
    public RequestPage requests(Integer limit, String cursor) {
        StringBuilder query = new StringBuilder();
        if (limit != null) {
            query.append("limit=").append(limit);
        }
        if (cursor != null && !cursor.isEmpty()) {
            if (query.length() > 0) {
                query.append('&');
            }
            query.append("cursor=").append(encode(cursor));
        }
        String path = "/v1/requests" + (query.length() > 0 ? "?" + query : "");
        return new RequestPage(request("GET", path, null, null, null, false, true));
    }

    /**
     * The preset catalog. No API key is required for this endpoint.
     *
     * <p>Pick a preset from here rather than from memory — presets are versioned, and the
     * catalog is the source of truth for both the names and the fields.
     */
    public List<Preset> presets() {
        Map<String, Object> body = request("GET", "/v1/presets", null, null, null, false, false);
        List<Preset> presets = new ArrayList<>();
        if (body.get("data") instanceof List<?> items) {
            for (Object item : items) {
                if (item instanceof Map<?, ?> map) {
                    presets.add(new Preset(ExtractionResult.cast(map)));
                }
            }
        }
        return List.copyOf(presets);
    }

    /** One preset with its full field definitions. Read this before mapping field names. */
    public Preset preset(String name) {
        return new Preset(request("GET", "/v1/presets/" + encode(name), null, null, null, false, false));
    }

    /* ----------------------------------------------------------- saved schemas */

    /** Every schema saved on this account. */
    public List<SavedSchema> schemas() {
        Map<String, Object> body = request("GET", "/v1/schemas", null, null, null, false, true);
        List<SavedSchema> schemas = new ArrayList<>();
        if (body.get("data") instanceof List<?> items) {
            for (Object item : items) {
                if (item instanceof Map<?, ?> map) {
                    schemas.add(new SavedSchema(ExtractionResult.cast(map)));
                }
            }
        }
        return List.copyOf(schemas);
    }

    public SavedSchema schema(String name) {
        return new SavedSchema(request("GET", "/v1/schemas/" + encode(name), null, null, null, false, true));
    }

    /**
     * Saves a preset + custom-field combination under a name, for later use as
     * {@link AnalyzeRequest.Builder#schemaName}.
     *
     * <p>The definition is compiled before it is stored, so an invalid schema fails here
     * rather than on the first extraction that uses it.
     */
    public SavedSchema createSchema(String name, String preset, Map<String, Object> schema) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        if (preset != null) {
            body.put("preset", preset);
        }
        if (schema != null) {
            body.put("schema", schema);
        }
        return new SavedSchema(request(
                "POST", "/v1/schemas", Json.write(body).getBytes(StandardCharsets.UTF_8),
                "application/json", null, false, true));
    }

    /** Replaces a saved schema in place. */
    public SavedSchema updateSchema(String name, String preset, Map<String, Object> schema) {
        Map<String, Object> body = new LinkedHashMap<>();
        if (preset != null) {
            body.put("preset", preset);
        }
        if (schema != null) {
            body.put("schema", schema);
        }
        return new SavedSchema(request(
                "PUT", "/v1/schemas/" + encode(name), Json.write(body).getBytes(StandardCharsets.UTF_8),
                "application/json", null, false, true));
    }

    public void deleteSchema(String name) {
        request("DELETE", "/v1/schemas/" + encode(name), null, null, null, false, true);
    }

    /* -------------------------------------------------------------- transport */

    private Map<String, Object> submit(
            String path, FileSource source, Map<String, Object> fields, String idempotencyKey) {
        if (source == null) {
            throw new UsageException("Provide a file: FileSource.of(...), ofBytes, ofStream, ofUrl or ofBase64.");
        }

        Map<String, Object> clean = new LinkedHashMap<>();
        fields.forEach((name, value) -> {
            if (value != null) {
                clean.put(name, value);
            }
        });

        if (source.kind == FileSource.Kind.BYTES) {
            // Local bytes go out as multipart.
            String boundary = "----visionapi" + UUID.randomUUID().toString().replace("-", "");
            byte[] body = multipart(boundary, clean, source);
            return request("POST", path, body, "multipart/form-data; boundary=" + boundary,
                    idempotencyKey, true, true);
        }

        // A URL or a base64 payload goes out as JSON — smaller, and no pointless encode
        // step. Both forms use identical field names, so the endpoint cannot tell them apart.
        Map<String, Object> payload = new LinkedHashMap<>(clean);
        payload.put(source.kind == FileSource.Kind.URL ? "file_url" : "file_base64", source.value);
        return request("POST", path, Json.write(payload).getBytes(StandardCharsets.UTF_8),
                "application/json", idempotencyKey, true, true);
    }

    private static byte[] multipart(String boundary, Map<String, Object> fields, FileSource file) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            for (Map.Entry<String, Object> entry : fields.entrySet()) {
                for (String part : parts(entry.getValue())) {
                    out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
                    out.write(("Content-Disposition: form-data; name=\"" + entry.getKey() + "\"\r\n\r\n")
                            .getBytes(StandardCharsets.UTF_8));
                    out.write(part.getBytes(StandardCharsets.UTF_8));
                    out.write("\r\n".getBytes(StandardCharsets.UTF_8));
                }
            }
            out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(("Content-Disposition: form-data; name=\"file\"; filename=\"" + file.filename + "\"\r\n")
                    .getBytes(StandardCharsets.UTF_8));
            out.write(("Content-Type: " + file.contentType() + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            out.write(file.bytes);
            out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UsageException("Could not build the request body: " + e.getMessage());
        }
        return out.toByteArray();
    }

    /** A list becomes repeated parts — which is how {@code questions} is meant to arrive. */
    private static List<String> parts(Object value) {
        if (value instanceof List<?> items) {
            List<String> out = new ArrayList<>(items.size());
            for (Object item : items) {
                out.add(item instanceof String s ? s : Json.write(item));
            }
            return out;
        }
        if (value instanceof Map<?, ?>) {
            return List.of(Json.write(value));
        }
        return List.of(String.valueOf(value));
    }

    private Map<String, Object> request(
            String method,
            String path,
            byte[] body,
            String contentType,
            String idempotencyKey,
            boolean billable,
            boolean auth) {

        HttpRequest.Builder base = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(timeout)
                .header("Accept", "application/json")
                .header("User-Agent", userAgent);

        headers.forEach(base::header);
        if (auth) {
            base.header("Authorization", "Bearer " + apiKey);
        }
        if (contentType != null) {
            base.header("Content-Type", contentType);
        }

        // A retried upload without a key is a second charge, so the client supplies one for
        // every billable POST. A failed attempt releases the key server-side, so retrying
        // with the same one is exactly the intended use.
        String key = idempotencyKey;
        if (key == null && billable && autoIdempotency) {
            key = UUID.randomUUID().toString();
        }
        if (key != null) {
            base.header("Idempotency-Key", key);
        }

        base.method(method, body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofByteArray(body));

        HttpRequest httpRequest = base.build();
        RuntimeException lastError = null;

        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            HttpResponse<String> response;
            try {
                response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            } catch (IOException e) {
                lastError = new ConnectionException("Request to " + path + " failed: " + e.getMessage(), e);
                if (attempt < maxRetries) {
                    sleep(backoff(attempt));
                    continue;
                }
                throw lastError;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ConnectionException("Request to " + path + " was interrupted", e);
            }

            String raw = response.body();
            if (response.statusCode() == 204 || raw == null || raw.isEmpty()) {
                return Map.of();
            }

            Object parsed;
            try {
                parsed = Json.parse(raw);
            } catch (RuntimeException e) {
                parsed = raw;
            }

            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return parsed instanceof Map<?, ?> map ? ExtractionResult.cast(map) : Map.of();
            }

            ApiException error = errorFor(response.statusCode(), parsed, response.headers());
            if (RETRYABLE_STATUS.contains(response.statusCode()) && error.isRetryable() && attempt < maxRetries) {
                // 429 carries the server's own number. Honor it; do not invent a backoff.
                Duration wait = error instanceof RateLimitException limit && !limit.retryAfter().isZero()
                        ? limit.retryAfter()
                        : backoff(attempt);
                sleep(wait);
                continue;
            }
            throw error;
        }

        throw lastError != null ? lastError : new ConnectionException("Request failed after retries", null);
    }

    @SuppressWarnings("unchecked")
    private static ApiException errorFor(int status, Object parsed, HttpHeaders responseHeaders) {
        String code = null;
        String message = null;
        Map<String, Object> details = Map.of();

        if (parsed instanceof Map<?, ?> body && body.get("error") instanceof Map<?, ?> envelope) {
            code = envelope.get("code") instanceof String s ? s : null;
            message = envelope.get("message") instanceof String s ? s : "";
            if (envelope.get("details") instanceof Map<?, ?> d) {
                details = (Map<String, Object>) d;
            }
        }
        if (code == null || code.isEmpty()) {
            code = "http_" + status;
            String text = parsed instanceof String s ? s : "";
            message = text.isEmpty()
                    ? "The API returned HTTP " + status + " with no error envelope."
                    : text.substring(0, Math.min(500, text.length()));
        }

        // An unrecognised code still produces a structured ApiException with the code
        // intact, so a new server-side code degrades to "unknown but structured".
        return switch (code) {
            case ErrorCode.INVALID_REQUEST -> new InvalidRequestException(status, code, message, details, responseHeaders);
            case ErrorCode.INVALID_API_KEY, ErrorCode.UNAUTHORIZED ->
                    new AuthenticationException(status, code, message, details, responseHeaders);
            case ErrorCode.FORBIDDEN, ErrorCode.EMAIL_NOT_VERIFIED ->
                    new PermissionDeniedException(status, code, message, details, responseHeaders);
            case ErrorCode.INSUFFICIENT_CREDITS ->
                    new InsufficientCreditsException(status, code, message, details, responseHeaders);
            case ErrorCode.TASK_NOT_FOUND, ErrorCode.SCHEMA_NOT_FOUND, ErrorCode.NOT_FOUND ->
                    new NotFoundException(status, code, message, details, responseHeaders);
            case ErrorCode.CONFLICT -> new ConflictException(status, code, message, details, responseHeaders);
            case ErrorCode.RESULT_EXPIRED -> new ResultExpiredException(status, code, message, details, responseHeaders);
            case ErrorCode.FILE_TOO_LARGE, ErrorCode.PAGE_LIMIT_EXCEEDED ->
                    new PayloadTooLargeException(status, code, message, details, responseHeaders);
            case ErrorCode.UNSUPPORTED_TYPE ->
                    new UnsupportedTypeException(status, code, message, details, responseHeaders);
            case ErrorCode.PDF_ENCRYPTED, ErrorCode.INVALID_PAGE_SELECTION, ErrorCode.INVALID_SCHEMA,
                 ErrorCode.SCHEMA_FIELD_CONFLICT, ErrorCode.TOO_MANY_QUESTIONS ->
                    new UnprocessableException(status, code, message, details, responseHeaders);
            case ErrorCode.RATE_LIMITED, ErrorCode.TOO_MANY_TASKS ->
                    new RateLimitException(status, code, message, details, responseHeaders);
            case ErrorCode.INTERNAL_ERROR -> new InternalException(status, code, message, details, responseHeaders);
            case ErrorCode.PROVIDER_ERROR -> new ProviderException(status, code, message, details, responseHeaders);
            case ErrorCode.SYNC_TIMEOUT -> new SyncTimeoutException(status, code, message, details, responseHeaders);
            default -> byStatus(status, code, message, details, responseHeaders);
        };
    }

    private static ApiException byStatus(
            int status, String code, String message, Map<String, Object> details, HttpHeaders headers) {
        return switch (status) {
            case 400 -> new InvalidRequestException(status, code, message, details, headers);
            case 401 -> new AuthenticationException(status, code, message, details, headers);
            case 402 -> new InsufficientCreditsException(status, code, message, details, headers);
            case 403 -> new PermissionDeniedException(status, code, message, details, headers);
            case 404 -> new NotFoundException(status, code, message, details, headers);
            case 409 -> new ConflictException(status, code, message, details, headers);
            case 410 -> new ResultExpiredException(status, code, message, details, headers);
            case 413 -> new PayloadTooLargeException(status, code, message, details, headers);
            case 415 -> new UnsupportedTypeException(status, code, message, details, headers);
            case 422 -> new UnprocessableException(status, code, message, details, headers);
            case 429 -> new RateLimitException(status, code, message, details, headers);
            case 500 -> new InternalException(status, code, message, details, headers);
            case 502 -> new ProviderException(status, code, message, details, headers);
            case 504 -> new SyncTimeoutException(status, code, message, details, headers);
            default -> new ApiException(status, code, message, details, headers);
        };
    }

    /** Exponential backoff with jitter, for the failures that carry no {@code Retry-After}. */
    private static Duration backoff(int attempt) {
        double base = Math.min(500 * Math.pow(2, attempt), 8000);
        return Duration.ofMillis((long) (base * (0.75 + ThreadLocalRandom.current().nextDouble() * 0.5)));
    }

    private static void sleep(Duration duration) {
        try {
            Thread.sleep(Math.max(0, duration.toMillis()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ConnectionException("Interrupted while waiting to retry", e);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
