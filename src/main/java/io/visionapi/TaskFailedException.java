package io.visionapi;

import java.util.Map;

/** An async task came back {@code failed}. A failed task costs 0 credits. */
public class TaskFailedException extends VisionException {

    private static final long serialVersionUID = 1L;

    private final String taskId;
    private final String code;
    private final transient Map<String, Object> details;

    public TaskFailedException(String taskId, String code, String message, Map<String, Object> details) {
        super("Task " + taskId + " failed \u2014 " + code + ": " + message);
        this.taskId = taskId;
        this.code = code;
        this.details = details == null ? Map.of() : Map.copyOf(details);
    }

    public String taskId() {
        return taskId;
    }

    /** The worker's error code — the same catalogue as {@link ApiException#code()}. */
    public String code() {
        return code;
    }

    public Map<String, Object> details() {
        return details;
    }
}
