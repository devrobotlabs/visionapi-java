package io.visionapi;

import java.util.Map;

/**
 * The balance and its per-bucket breakdown. Buckets are spent in this order:
 * subscription → rollover → pack → welcome.
 */
public final class Credits {

    private final Map<String, Object> raw;

    Credits(Map<String, Object> raw) {
        this.raw = raw;
    }

    public int balance() {
        return Responses.intValue(raw.get("balance"));
    }

    public int subscription() {
        return bucket("subscription");
    }

    public int rollover() {
        return bucket("rollover");
    }

    public int pack() {
        return bucket("pack");
    }

    /** The 50 credits a new verified account starts with. */
    public int welcome() {
        return bucket("welcome");
    }

    public Map<String, Object> raw() {
        return raw;
    }

    private int bucket(String name) {
        return raw.get("buckets") instanceof Map<?, ?> buckets ? Responses.intValue(buckets.get(name)) : 0;
    }
}
