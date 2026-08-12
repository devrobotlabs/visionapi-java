package io.visionapi;

/**
 * The machine-readable half of an answer. Branch on this rather than parsing the prose.
 *
 * <p>{@link #UNCERTAIN} is a yes/no question the images do not settle — a real answer, not a
 * failure — and {@link #NOT_APPLICABLE} means it was not a yes/no question in the first
 * place.
 */
public enum Verdict {
    YES("yes"),
    NO("no"),
    UNCERTAIN("uncertain"),
    NOT_APPLICABLE("n/a");

    private final String wire;

    Verdict(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }

    public static Verdict from(Object value) {
        if (value instanceof String s) {
            for (Verdict v : values()) {
                if (v.wire.equals(s)) {
                    return v;
                }
            }
        }
        return NOT_APPLICABLE;
    }
}
