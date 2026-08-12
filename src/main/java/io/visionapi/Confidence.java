package io.visionapi;

/** The confidence attached to every extracted scalar. */
public enum Confidence {
    LOW("low"),
    MID("mid"),
    HIGH("high");

    private final String wire;

    Confidence(String wire) {
        this.wire = wire;
    }

    /** The value as it appears on the wire. */
    public String wire() {
        return wire;
    }

    /** Whether this confidence meets the given level. */
    public boolean atLeast(Confidence level) {
        return ordinal() >= level.ordinal();
    }

    /** Reads a wire value. Anything unrecognised is treated as {@link #LOW}. */
    public static Confidence from(Object value) {
        if (value instanceof String s) {
            for (Confidence c : values()) {
                if (c.wire.equals(s)) {
                    return c;
                }
            }
        }
        return LOW;
    }
}
