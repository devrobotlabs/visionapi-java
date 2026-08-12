package io.visionapi;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A preset or custom-schema extraction, keyed by field name.
 *
 * <p>Two rules explain almost every surprise:
 *
 * <ol>
 *   <li>Every scalar is wrapped in a {@link Field} — value plus confidence.
 *   <li>A preset response contains every field of that preset, including the ones the
 *       document does not carry. A present key is not a found value.
 * </ol>
 *
 * <p>Line-item arrays are the one shape worth reading twice: the array itself is
 * <em>not</em> wrapped, only each cell inside each row is. That is why {@link #rows} gives
 * you a list of {@link Row} rather than one {@link Field} holding a list.
 *
 * <p>Every accessor is safe on a field the result does not carry — {@link #field} returns an
 * absent {@link Field}, {@link #rows} an empty list — so reading an optional field never
 * needs a null check.
 */
public final class ExtractionResult {

    private final Map<String, Object> raw;

    ExtractionResult(Map<String, Object> raw) {
        this.raw = raw == null ? Map.of() : raw;
    }

    /** A scalar field. Never null; check {@link Field#isNull()} or use its accessors. */
    public Field field(String name) {
        Object node = raw.get(name);
        return isLeaf(node) ? toField(node) : Field.ABSENT;
    }

    /** A line-item array. Empty when the field is absent or the document had no lines. */
    public List<Row> rows(String name) {
        if (!(raw.get(name) instanceof List<?> items)) {
            return List.of();
        }
        List<Row> rows = new ArrayList<>(items.size());
        for (Object item : items) {
            if (item instanceof Map<?, ?> map) {
                rows.add(new Row(cast(map)));
            }
        }
        return List.copyOf(rows);
    }

    /** An object field's members, wrapped per member just like a row. */
    public Row block(String name) {
        Object node = raw.get(name);
        if (node instanceof Map<?, ?> map && !isLeaf(node)) {
            return new Row(cast(map));
        }
        return new Row(Map.of());
    }

    /** Every field name the response carries, including the ones that came back null. */
    public java.util.Set<String> names() {
        return raw.keySet();
    }

    /** The fields the document actually carried — everything whose value is not null. */
    public List<String> present() {
        List<String> found = new ArrayList<>();
        raw.forEach((name, node) -> {
            if (node instanceof List<?> items) {
                if (!items.isEmpty()) {
                    found.add(name);
                }
            } else if (isLeaf(node)) {
                if (toField(node).value() != null) {
                    found.add(name);
                }
            } else if (node != null) {
                found.add(name);
            }
        });
        return List.copyOf(found);
    }

    /** The fields that came back empty — a "did this document have what we need" check. */
    public List<String> missing() {
        List<String> found = present();
        return raw.keySet().stream().filter(name -> !found.contains(name)).toList();
    }

    /**
     * The scalar fields found but below {@code level} — your review queue.
     *
     * <p>Extract at the default {@code minConfidence = LOW} so nothing is silently dropped,
     * then route what came back weak to a human instead of trusting it.
     */
    public List<String> belowConfidence(Confidence level) {
        List<String> weak = new ArrayList<>();
        raw.forEach((name, node) -> {
            if (isLeaf(node)) {
                Field field = toField(node);
                if (!field.isNull() && !field.atLeast(level)) {
                    weak.add(name);
                }
            }
        });
        return List.copyOf(weak);
    }

    /**
     * Drops the wrappers, recursively: {@code {"total": {"value": 12, …}}} becomes
     * {@code {"total": 12}}, and a line-item array becomes a list of plain maps.
     *
     * <p>Absent fields stay as null, because "the preset has this field and the document did
     * not carry it" is information. Use {@link #unwrap(boolean)} to leave them out.
     */
    public Map<String, Object> unwrap() {
        return unwrap(false);
    }

    /** {@link #unwrap()}, optionally keeping only the fields that were found. */
    public Map<String, Object> unwrap(boolean dropNull) {
        return unwrapMap(raw, dropNull);
    }

    /** The response exactly as it arrived, for anything this class does not model. */
    public Map<String, Object> raw() {
        return raw;
    }

    @Override
    public String toString() {
        return "ExtractionResult" + unwrap(true);
    }

    /* ----------------------------------------------------------- internals */

    static Map<String, Object> unwrapMap(Map<String, Object> source, boolean dropNull) {
        Map<String, Object> out = new LinkedHashMap<>();
        source.forEach((name, node) -> {
            if (node instanceof List<?> items) {
                List<Object> rows = new ArrayList<>();
                for (Object item : items) {
                    if (item instanceof Map<?, ?> map) {
                        rows.add(unwrapMap(cast(map), dropNull));
                    }
                }
                if (!dropNull || !rows.isEmpty()) {
                    out.put(name, rows);
                }
            } else if (isLeaf(node)) {
                Object value = toField(node).value();
                if (!dropNull || value != null) {
                    out.put(name, value);
                }
            } else if (node instanceof Map<?, ?> map) {
                out.put(name, unwrapMap(cast(map), dropNull));
            }
        });
        return out;
    }

    static boolean isLeaf(Object node) {
        return node instanceof Map<?, ?> map && map.containsKey("value") && map.containsKey("confidence");
    }

    static Field toField(Object node) {
        Map<?, ?> map = (Map<?, ?>) node;
        return new Field(map.get("value"), Confidence.from(map.get("confidence")));
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> cast(Map<?, ?> map) {
        return (Map<String, Object>) map;
    }
}
