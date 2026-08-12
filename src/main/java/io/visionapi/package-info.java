/**
 * Official Java client for the <a href="https://visionapi.io">Vision API</a> — credit-based
 * OCR and visual intelligence.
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
 * String id = res.result().field("invoice_id").asString().orElse("(none)");
 * }</pre>
 *
 * <p>Start at {@link io.visionapi.VisionApi}. Documentation:
 * <a href="https://docs.visionapi.io">docs.visionapi.io</a>; API keys:
 * <a href="https://app.visionapi.io/dashboard/keys">the dashboard</a>.
 */
package io.visionapi;
