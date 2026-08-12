package io.visionapi;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * A wrapped scalar: one extracted value plus the confidence in it.
 *
 * <p>A key being present does not mean a value was found. A preset response contains
 * <em>all</em> of the preset's fields, and the ones the document does not carry come back
 * with a null value and {@link Confidence#LOW}. Check {@link #isNull()}, or use the
 * {@code Optional} accessors, which collapse "not in the schema" and "not in the document"
 * into an empty result — usually what you want.
 *
 * <p>An array field of scalars is a leaf too: its value is the list, readable through
 * {@link #asStrings()}.
 */
public final class Field {

    /** The zero value, returned for a field the result does not carry. */
    static final Field ABSENT = new Field(null, Confidence.LOW);

    private final Object value;
    private final Confidence confidence;

    Field(Object value, Confidence confidence) {
        this.value = value;
        this.confidence = confidence;
    }

    /** The raw value: String, Long, Double, Boolean, List, or null. */
    public Object value() {
        return value;
    }

    public Confidence confidence() {
        return confidence;
    }

    /** Whether the document carried no value for this field. */
    public boolean isNull() {
        return value == null;
    }

    /** Whether this field's confidence meets the given level. */
    public boolean atLeast(Confidence level) {
        return !isNull() && confidence.atLeast(level);
    }

    public Optional<String> asString() {
        return value instanceof String s ? Optional.of(s) : Optional.empty();
    }

    /** A numeric value. The API coerces both {@code 1.234,56} and {@code 1,234.56}. */
    public OptionalDouble asDouble() {
        return value instanceof Number n ? OptionalDouble.of(n.doubleValue()) : OptionalDouble.empty();
    }

    public OptionalInt asInt() {
        return value instanceof Number n ? OptionalInt.of(n.intValue()) : OptionalInt.empty();
    }

    public Optional<Boolean> asBoolean() {
        return value instanceof Boolean b ? Optional.of(b) : Optional.empty();
    }

    /**
     * A date field. The API normalizes every recognizable rendering to ISO 8601
     * {@code YYYY-MM-DD} before returning, so this is a plain parse rather than a guess.
     */
    public Optional<LocalDate> asDate() {
        if (!(value instanceof String s) || s.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(s));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    /** The elements of an array-of-scalars field, as strings. Empty when absent. */
    public List<String> asStrings() {
        if (!(value instanceof List<?> items)) {
            return List.of();
        }
        return items.stream().filter(java.util.Objects::nonNull).map(String::valueOf).toList();
    }

    @Override
    public String toString() {
        return "Field[value=" + value + ", confidence=" + confidence.wire() + "]";
    }
}
