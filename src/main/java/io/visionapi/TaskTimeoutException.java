package io.visionapi;

import java.time.Duration;

/**
 * {@link VisionApi#waitForTask} gave up while the task was still running. The task itself
 * keeps going, so the id is still worth polling later.
 */
public class TaskTimeoutException extends VisionException {

    private static final long serialVersionUID = 1L;

    private final String taskId;

    public TaskTimeoutException(String taskId, Duration waited) {
        super("Task " + taskId + " did not finish within " + waited.toSeconds() + "s.");
        this.taskId = taskId;
    }

    public String taskId() {
        return taskId;
    }
}
