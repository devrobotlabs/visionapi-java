package io.visionapi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Offline tests: a JDK HTTP server stands in for the API, so no key and no network.
 *
 * <pre>mvn test</pre>
 */
class VisionApiTest {

    private static final String KEY = "sk_live_test";

    private HttpServer server;
    private final Deque<Canned> responses = new ArrayDeque<>();
    private final List<Captured> calls = new ArrayList<>();

    private record Canned(int status, String body, Map<String, String> headers) {
    }

    private record Captured(String method, String path, String query, Map<String, String> headers, String body) {
    }

    private VisionApi start(VisionApi.Builder builder) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
        return builder.apiKey(KEY).baseUrl("http://127.0.0.1:" + server.getAddress().getPort()).build();
    }

    private VisionApi start() throws IOException {
        return start(VisionApi.builder());
    }

    private void handle(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> headers = new java.util.HashMap<>();
        exchange.getRequestHeaders().forEach((name, values) -> headers.put(name.toLowerCase(), values.get(0)));
        calls.add(new Captured(
                exchange.getRequestMethod(),
                exchange.getRequestURI().getPath(),
                exchange.getRequestURI().getQuery(),
                headers,
                body));

        Canned canned = responses.isEmpty() ? new Canned(200, "{}", Map.of()) : responses.removeFirst();
        canned.headers().forEach((name, value) -> exchange.getResponseHeaders().add(name, value));
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        byte[] payload = canned.body().getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(canned.status(), payload.length);
        exchange.getResponseBody().write(payload);
        exchange.close();
    }

    private void queue(int status, String body) {
        responses.add(new Canned(status, body, Map.of()));
    }

    private void queue(int status, String body, Map<String, String> headers) {
        responses.add(new Canned(status, body, headers));
    }

    private void queueError(int status, String code) {
        queue(status, "{\"error\":{\"code\":\"" + code + "\",\"message\":\"nope\"}}");
    }

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void analyzeSendsMultipartWithTheWireFieldNames() throws Exception {
        Path file = Files.createTempFile("invoice", ".png");
        Files.write(file, new byte[] {(byte) 0x89, 'P', 'N', 'G'});

        VisionApi vision = start();
        queue(200, """
                {"id":"req_1","status":"completed","credits_used":1,"credits_remaining":10,"pages":1,
                 "preset":"invoice",
                 "result":{"total":{"value":12.5,"confidence":"high"},
                           "carrier":{"value":null,"confidence":"low"},
                           "line_item":[{"description":{"value":"Widget","confidence":"high"},
                                         "amount":{"value":25,"confidence":"mid"}}]}}""");

        AnalyzeResponse res = vision.analyze(AnalyzeRequest.builder()
                .file(file)
                .preset("invoice")
                .minConfidence(Confidence.MID)
                .languageHint("es")
                .schema(Schema.of("machine_serial", "Serial number"))
                .build());

        assertEquals(12.5, res.result().field("total").asDouble().orElseThrow());
        assertTrue(res.result().field("carrier").isNull(), "a present key is not a found value");
        assertEquals("Widget", res.result().rows("line_item").get(0).field("description").asString().orElseThrow());
        // A field the preset does not carry must not blow up.
        assertTrue(res.result().field("nonexistent").isNull());

        Captured call = calls.get(0);
        assertEquals("/v1/analyze", call.path());
        assertEquals("Bearer " + KEY, call.headers().get("authorization"));
        assertNotNull(call.headers().get("idempotency-key"), "a key is generated for billable POSTs");
        assertTrue(call.headers().get("content-type").startsWith("multipart/form-data; boundary="));

        assertTrue(call.body().contains("name=\"preset\"\r\n\r\ninvoice"));
        assertTrue(call.body().contains("name=\"min_confidence\"\r\n\r\nmid"));
        assertTrue(call.body().contains("{\"machine_serial\":\"Serial number\"}"));
        assertTrue(call.body().contains("filename=\"" + file.getFileName() + "\""));

        Files.deleteIfExists(file);
    }

    @Test
    void urlSourceGoesOutAsJson() throws Exception {
        VisionApi vision = start();
        queue(200, "{\"id\":\"req_2\"}");

        vision.analyze(AnalyzeRequest.builder()
                .fileUrl("https://example.com/a.pdf")
                .preset("receipt")
                .pages("1-2")
                .build());

        Captured call = calls.get(0);
        assertEquals("application/json", call.headers().get("content-type"));
        @SuppressWarnings("unchecked")
        Map<String, Object> payload = (Map<String, Object>) Json.parse(call.body());
        assertEquals("receipt", payload.get("preset"));
        assertEquals("1-2", payload.get("pages"));
        assertEquals("https://example.com/a.pdf", payload.get("file_url"));
    }

    @Test
    void badArgumentsFailBeforeAnyRequest() throws Exception {
        VisionApi vision = start();

        assertThrows(UsageException.class, () -> vision.analyze(AnalyzeRequest.builder().preset("invoice").build()));
        assertThrows(UsageException.class, () -> AnalyzeRequest.builder()
                .fileUrl("https://x/y.png").preset("invoice").schemaName("saved").build());
        assertThrows(UsageException.class, () -> AnalyzeRequest.builder()
                .fileUrl("https://x/y.png").output("text").preset("invoice").build());
        assertThrows(UsageException.class, () -> AskRequest.builder()
                .fileUrl("https://x/y.png").questions("1", "2", "3", "4", "5", "6").build());
        assertThrows(UsageException.class, () -> AskRequest.builder().fileUrl("https://x/y.png").build());
        assertThrows(UsageException.class, () -> FileSource.of("https://example.com/a.pdf"));

        assertTrue(calls.isEmpty(), "nothing reached the network, so nothing could be charged");
    }

    @Test
    void missingKeyIsAUsageError() {
        assertThrows(UsageException.class, () -> VisionApi.builder().apiKey("").build());
    }

    @Test
    void rateLimitIsRetriedWithTheSameIdempotencyKey() throws Exception {
        VisionApi vision = start();
        queue(429, "{\"error\":{\"code\":\"rate_limited\",\"message\":\"slow down\"}}", Map.of("Retry-After", "0"));
        queue(200, "{\"id\":\"req_3\",\"credits_used\":1}");

        AnalyzeResponse res = vision.analyze(AnalyzeRequest.builder()
                .fileUrl("https://example.com/a.png").preset("receipt").build());

        assertEquals("req_3", res.id());
        assertEquals(2, calls.size());
        assertEquals(calls.get(0).headers().get("idempotency-key"),
                calls.get(1).headers().get("idempotency-key"),
                "a retry must replay, not re-charge");
    }

    @Test
    void insufficientCreditsIsNeverRetried() throws Exception {
        VisionApi vision = start();
        queue(402, """
                {"error":{"code":"insufficient_credits","message":"not enough",
                          "details":{"required":3,"available":1}}}""");

        InsufficientCreditsException error = assertThrows(InsufficientCreditsException.class, () ->
                vision.analyze(AnalyzeRequest.builder()
                        .fileUrl("https://example.com/a.png").preset("receipt").build()));

        assertEquals(3, error.required().orElseThrow());
        assertEquals(1, error.available().orElseThrow());
        assertFalse(error.isRetryable());
        assertEquals(1, calls.size());
    }

    @Test
    void errorCodesMapToClasses() throws Exception {
        VisionApi vision = start(VisionApi.builder().maxRetries(0));
        queueError(415, ErrorCode.UNSUPPORTED_TYPE);
        queueError(504, ErrorCode.SYNC_TIMEOUT);
        queueError(409, ErrorCode.CONFLICT);
        // A code this version has not seen still arrives structured.
        queueError(418, "brand_new_code");

        DetectRequest request = DetectRequest.builder().fileUrl("https://example.com/a.png").build();

        assertInstanceOf(UnsupportedTypeException.class,
                assertThrows(ApiException.class, () -> vision.detect(request)));
        assertInstanceOf(SyncTimeoutException.class,
                assertThrows(ApiException.class, () -> vision.detect(request)));
        assertInstanceOf(ConflictException.class,
                assertThrows(ApiException.class, () -> vision.detect(request)));

        ApiException unknown = assertThrows(ApiException.class, () -> vision.detect(request));
        assertEquals("brand_new_code", unknown.code());
        assertEquals(418, unknown.statusCode());
    }

    @Test
    void waitForTaskPollsUntilItSettles() throws Exception {
        VisionApi vision = start();
        queue(202, "{\"task_id\":\"task_1\",\"status\":\"queued\"}");
        queue(200, "{\"task_id\":\"task_1\",\"status\":\"processing\"}");
        queue(200, """
                {"task_id":"task_1","status":"completed","credits_used":3,
                 "result":{"total":{"value":9,"confidence":"high"}}}""");

        Task task = vision.analyzeAndWait(
                AnalyzeRequest.builder().fileUrl("https://example.com/a.pdf").preset("invoice").build(),
                WaitOptions.defaults().pollInterval(Duration.ofMillis(1)));

        assertEquals(TaskStatus.COMPLETED, task.status());
        assertEquals(9, task.result().field("total").asInt().orElseThrow());
        assertEquals(3, calls.size());
        assertTrue(calls.get(0).body().contains("\"async\":true"));
    }

    @Test
    void failedTaskThrowsWithTheWorkerError() throws Exception {
        VisionApi vision = start();
        queue(202, "{\"task_id\":\"task_2\",\"status\":\"queued\"}");
        queue(200, """
                {"task_id":"task_2","status":"failed","credits_used":0,
                 "error":{"code":"provider_error","message":"failed after retries"}}""");

        TaskFailedException error = assertThrows(TaskFailedException.class, () -> vision.analyzeAndWait(
                AnalyzeRequest.builder().fileUrl("https://example.com/a.pdf").preset("invoice").build(),
                WaitOptions.defaults().pollInterval(Duration.ofMillis(1))));

        assertEquals(ErrorCode.PROVIDER_ERROR, error.code());
    }

    @Test
    void catalogEndpointsNeedNoKey() throws Exception {
        VisionApi vision = start();
        queue(200, "{\"data\":[{\"name\":\"invoice\",\"field_count\":37}]}");

        List<Preset> presets = vision.presets();

        assertEquals("invoice", presets.get(0).name());
        assertEquals(37, presets.get(0).fieldCount());
        assertFalse(calls.get(0).headers().containsKey("authorization"));
    }

    @Test
    void requestsPagingPassesTheCursor() throws Exception {
        VisionApi vision = start();
        queue(200, "{\"data\":[{\"id\":\"req_1\"}],\"next_cursor\":\"2026-01-01T00:00:00.000Z\"}");

        RequestPage page = vision.requests(50, null);

        assertEquals(1, page.data().size());
        assertEquals("2026-01-01T00:00:00.000Z", page.nextCursor().orElseThrow());
        assertTrue(calls.get(0).query().contains("limit=50"));
    }

    @Test
    void resultAccessorsUnderstandLeavesRowsAndBlocks() {
        @SuppressWarnings("unchecked")
        ExtractionResult result = new ExtractionResult((Map<String, Object>) Json.parse("""
                {"invoice_id":{"value":"A-1","confidence":"high"},
                 "total":{"value":10.5,"confidence":"mid"},
                 "is_paid":{"value":true,"confidence":"high"},
                 "invoice_date":{"value":"2026-02-14","confidence":"high"},
                 "refs":{"value":["a","b"],"confidence":"mid"},
                 "carrier":{"value":null,"confidence":"low"},
                 "line_item":[{"description":{"value":"Widget","confidence":"high"}}],
                 "seller":{"name":{"value":"ACME","confidence":"high"}}}"""));

        assertEquals("A-1", result.field("invoice_id").asString().orElseThrow());
        assertEquals(10.5, result.field("total").asDouble().orElseThrow());
        assertTrue(result.field("is_paid").asBoolean().orElseThrow());
        assertEquals(2026, result.field("invoice_date").asDate().orElseThrow().getYear());
        assertEquals(List.of("a", "b"), result.field("refs").asStrings());
        assertTrue(result.field("carrier").isNull());
        assertTrue(result.field("total").atLeast(Confidence.MID));
        assertFalse(result.field("total").atLeast(Confidence.HIGH));
        assertEquals("ACME", result.block("seller").field("name").asString().orElseThrow());
        assertEquals("Widget", result.rows("line_item").get(0).unwrap().get("description"));

        assertEquals(List.of("carrier"), result.missing());
        // `refs` is an array-of-scalars leaf, so it is a scalar for this purpose and its
        // "mid" confidence puts it in the review queue alongside `total`.
        assertEquals(List.of("total", "refs"), result.belowConfidence(Confidence.HIGH));
        assertEquals("A-1", result.unwrap().get("invoice_id"));
        assertFalse(result.unwrap(true).containsKey("carrier"));
    }

    @Test
    void webhookVerification() throws Exception {
        String secret = "whsec_test";
        byte[] body = ("{\"event\":\"task.completed\",\"task_id\":\"task_9\",\"status\":\"completed\","
                + "\"credits_used\":2,\"created_at\":\"2026-08-06T10:00:00.000Z\","
                + "\"result\":{\"result\":{\"total\":{\"value\":5,\"confidence\":\"high\"}}}}")
                .getBytes(StandardCharsets.UTF_8);
        long now = Instant.now().getEpochSecond();

        Webhook.Event event = Webhook.verify(body, "t=" + now + ",v1=" + sign(secret, now, body), secret);
        assertEquals("task_9", event.taskId());
        assertEquals(5, event.result().field("total").asInt().orElseThrow());

        // Rotation: several v1= parts, any one of which may match.
        String rotated = "t=" + now + ",v1=" + sign("old", now, body) + ",v1=" + sign(secret, now, body);
        assertEquals("task.completed", Webhook.verify(body, rotated, secret).event());

        assertThrows(WebhookSignatureException.class,
                () -> Webhook.verify(body, "t=" + now + ",v1=deadbeef", secret));
        assertThrows(WebhookSignatureException.class, () -> Webhook.verify(body, null, secret));
        assertThrows(WebhookSignatureException.class,
                () -> Webhook.verify(body, "v1=" + sign(secret, now, body), secret));

        // Replay: a delivery signed 10 minutes ago is outside the 5-minute tolerance.
        long old = now - 600;
        assertThrows(WebhookSignatureException.class,
                () -> Webhook.verify(body, "t=" + old + ",v1=" + sign(secret, old, body), secret));

        // A re-serialized body has different bytes, so it must not verify.
        byte[] reserialized = Json.write(Json.parse(new String(body, StandardCharsets.UTF_8)) + " ")
                .getBytes(StandardCharsets.UTF_8);
        assertThrows(WebhookSignatureException.class,
                () -> Webhook.verify(reserialized, "t=" + now + ",v1=" + sign(secret, now, body), secret));
    }

    private static String sign(String secret, long timestamp, byte[] body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
        mac.update(body);
        return HexFormat.of().formatHex(mac.doFinal());
    }

    @Test
    void jsonRoundTripsTheShapesTheApiUses() {
        String source = "{\"a\":1,\"b\":2.5,\"c\":\"x\\ny\",\"d\":true,\"e\":null,\"f\":[1,{\"g\":\"h\"}]}";
        @SuppressWarnings("unchecked")
        Map<String, Object> parsed = (Map<String, Object>) Json.parse(source);

        // Integers stay integers: a credit count read as 3.0 would print as "3.0".
        assertEquals(1L, parsed.get("a"));
        assertEquals(2.5, parsed.get("b"));
        assertEquals("x\ny", parsed.get("c"));
        assertEquals(Boolean.TRUE, parsed.get("d"));
        assertTrue(parsed.containsKey("e"));
        assertEquals(source, Json.write(parsed));
    }
}
