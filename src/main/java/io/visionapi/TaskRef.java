package io.visionapi;

import java.util.Map;

/** The 202 response to an async submission. */
public final class TaskRef {

    private final Map<String, Object> raw;

    TaskRef(Map<String, Object> raw) {
        this.raw = raw;
    }

    /** Pass this to {@link VisionApi#getTask} or {@link VisionApi#waitForTask}. */
    public String taskId() {
        return (String) raw.get("task_id");
    }

    public TaskStatus status() {
        return TaskStatus.from(raw.get("status"));
    }

    public Map<String, Object> raw() {
        return raw;
    }
}
