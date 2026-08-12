package io.visionapi;

import java.util.Map;
import java.util.Set;

/**
 * One row of a line-item array, or the members of an object field.
 *
 * <p>Confidence is per <em>cell</em>, not per row, so a row is a map of field name to
 * {@link Field}. There is only one nesting level: row members are always scalars.
 */
public final class Row {

    private final Map<String, Object> raw;

    Row(Map<String, Object> raw) {
        this.raw = raw == null ? Map.of() : raw;
    }

    /** A cell. Never null; check {@link Field#isNull()} or use its accessors. */
    public Field field(String name) {
        Object node = raw.get(name);
        return ExtractionResult.isLeaf(node) ? ExtractionResult.toField(node) : Field.ABSENT;
    }

    public Set<String> names() {
        return raw.keySet();
    }

    /**
     * Drops the wrappers from every cell — handy for feeding a row straight into a CSV
     * writer or a database row.
     */
    public Map<String, Object> unwrap() {
        return ExtractionResult.unwrapMap(raw, false);
    }

    /** The row exactly as it arrived. */
    public Map<String, Object> raw() {
        return raw;
    }

    @Override
    public String toString() {
        return "Row" + unwrap();
    }
}
