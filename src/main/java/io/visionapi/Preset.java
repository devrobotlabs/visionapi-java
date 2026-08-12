package io.visionapi;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A preset from the catalog.
 *
 * <p>Read field names from here rather than from memory: presets are versioned, and the
 * catalog is the source of truth. {@link VisionApi#presets()} returns summaries (no
 * {@link #fields()}); {@link VisionApi#preset(String)} returns one with its full field list.
 */
public final class Preset {

    /** One field of a preset. */
    public record PresetField(String name, String type, String description, boolean required, List<PresetField> items) {
    }

    private final Map<String, Object> raw;

    Preset(Map<String, Object> raw) {
        this.raw = raw;
    }

    public String name() {
        return (String) raw.get("name");
    }

    public String title() {
        return (String) raw.get("title");
    }

    /** Whether the classifier files this preset under documents or images. */
    public Modality kind() {
        return Modality.from(raw.get("kind"));
    }

    public int version() {
        return Responses.intValue(raw.get("version"));
    }

    /** What routes traffic to this preset under {@code preset("auto")}. */
    public String description() {
        return (String) raw.get("description");
    }

    /** Only on a catalog summary. */
    public int fieldCount() {
        return Responses.intValue(raw.get("field_count"));
    }

    /** Whether custom fields can be injected into this preset's line-item rows. */
    public boolean supportsLineItemCustomFields() {
        return Boolean.TRUE.equals(raw.get("supports_line_item_custom_fields"));
    }

    /** The name of the repeated-row array, when the preset has one. */
    public Optional<String> lineItemKey() {
        return Optional.ofNullable((String) raw.get("line_item_key"));
    }

    /** The fields always present in a response — ★ in the docs. */
    @SuppressWarnings("unchecked")
    public List<String> required() {
        return raw.get("required") instanceof List<?> items ? List.copyOf((List<String>) items) : List.of();
    }

    /** The full field list. Empty on a catalog summary. */
    public List<PresetField> fields() {
        return fields(raw.get("fields"));
    }

    public Map<String, Object> raw() {
        return raw;
    }

    private static List<PresetField> fields(Object node) {
        if (!(node instanceof List<?> items)) {
            return List.of();
        }
        List<PresetField> out = new ArrayList<>(items.size());
        for (Object item : items) {
            if (item instanceof Map<?, ?> map) {
                out.add(new PresetField(
                        (String) map.get("name"),
                        (String) map.get("type"),
                        (String) map.get("description"),
                        Boolean.TRUE.equals(map.get("required")),
                        fields(map.get("items"))));
            }
        }
        return List.copyOf(out);
    }
}
