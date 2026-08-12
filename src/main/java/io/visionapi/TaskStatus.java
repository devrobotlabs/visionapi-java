package io.visionapi;

/** The lifecycle of an async task. */
public enum TaskStatus {
    QUEUED("queued"),
    PROCESSING("processing"),
    COMPLETED("completed"),
    FAILED("failed");

    private final String wire;

    TaskStatus(String wire) {
        this.wire = wire;
    }

    public String wire() {
        return wire;
    }

    /** Whether the task has settled, either way. */
    public boolean isDone() {
        return this == COMPLETED || this == FAILED;
    }

    public static TaskStatus from(Object value) {
        if (value instanceof String s) {
            for (TaskStatus status : values()) {
                if (status.wire.equals(s)) {
                    return status;
                }
            }
        }
        return QUEUED;
    }
}
