package io.visionapi;

import java.util.Map;
import java.util.Optional;

/** Shared readers for the wire's loosely-typed members. */
final class Responses {

    static int intValue(Object node) {
        return node instanceof Number n ? n.intValue() : 0;
    }

    static ExtractionResult result(Object node) {
        return new ExtractionResult(node instanceof Map<?, ?> map ? ExtractionResult.cast(map) : Map.of());
    }

    static Optional<Detection> detection(Object node) {
        return node instanceof Map<?, ?> map
                ? Optional.of(new Detection(ExtractionResult.cast(map)))
                : Optional.empty();
    }

    private Responses() {
    }
}
