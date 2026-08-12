package io.visionapi;

/** What the classifier decides a file is before it picks a preset. */
public enum Modality {
    DOCUMENT("document"),
    IMAGE("image");

    private final String wire;

    Modality(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }

    public static Modality from(Object value) {
        return "image".equals(value) ? IMAGE : DOCUMENT;
    }
}
