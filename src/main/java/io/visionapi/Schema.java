package io.visionapi;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A builder for custom fields.
 *
 * <p>A schema is a flat map: each key is a field name, each value describes what to
 * extract. It is compiled <em>before</em> any credit moves, so a bad schema costs nothing
 * (422 {@code invalid_schema}).
 *
 * <pre>{@code
 * Schema.builder()
 *     .field("machine_serial", "Serial number of the machine being invoiced")
 *     .number("total_net", "Total before tax")
 *     .date("signed_on", "Date the contract was signed")
 *     .lineItem(Schema.of("lot_number", "The lot number printed on this line"))
 *     .build();
 * }</pre>
 *
 * <p>Field names must match {@code ^[a-z][a-z0-9_]{0,63}$}. <strong>Descriptions are the
 * prompt</strong>: "The invoice number exactly as printed, without the #" extracts better
 * than "invoice number".
 */
public final class Schema {

    private Schema() {
    }

    /** A one-field schema, for the common case. */
    public static Map<String, Object> of(String name, String description) {
        return Map.of(name, description);
    }

    public static Builder builder() {
        return new Builder();
    }

    /** @see Schema */
    public static final class Builder {

        private final Map<String, Object> fields = new LinkedHashMap<>();

        /** A string field — the default type. */
        public Builder field(String name, String description) {
            fields.put(name, description);
            return this;
        }

        /** A number field. Both {@code 1.234,56} and {@code 1,234.56} are parsed. */
        public Builder number(String name, String description) {
            return typed(name, "number", description);
        }

        /** A boolean field. */
        public Builder bool(String name, String description) {
            return typed(name, "boolean", description);
        }

        /** A date field. Values come back as ISO 8601 {@code YYYY-MM-DD}. */
        public Builder date(String name, String description) {
            return typed(name, "date", description);
        }

        /** An array of scalars. {@code itemType} is string, number, boolean or date. */
        public Builder array(String name, String description, String itemType) {
            fields.put(name, Map.of("type", "array", "description", description, "items", itemType));
            return this;
        }

        /** An object field with scalar members. */
        public Builder object(String name, String description, Map<String, Object> properties) {
            fields.put(name, Map.of("type", "object", "description", description, "properties", properties));
            return this;
        }

        /**
         * Injects fields into every row of the preset's line-item array.
         *
         * <p>Only meaningful with a preset that has line items; with a bare custom schema
         * there is nothing to inject into.
         */
        public Builder lineItem(Map<String, Object> fieldsPerRow) {
            fields.put("line_item", fieldsPerRow);
            return this;
        }

        private Builder typed(String name, String type, String description) {
            fields.put(name, Map.of("type", type, "description", description));
            return this;
        }

        public Map<String, Object> build() {
            return Map.copyOf(fields);
        }
    }
}
