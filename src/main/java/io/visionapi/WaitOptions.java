package io.visionapi;

import java.time.Duration;
import java.util.function.Consumer;

/**
 * How {@link VisionApi#waitForTask} should poll.
 *
 * <pre>{@code
 * WaitOptions.defaults()
 *     .pollInterval(Duration.ofSeconds(2))
 *     .maxWait(Duration.ofMinutes(15))
 *     .onPoll(task -> log.info("still {}", task.status()));
 * }</pre>
 */
public final class WaitOptions {

    private Duration pollInterval = Duration.ofSeconds(2);
    private Duration maxWait = Duration.ofMinutes(10);
    private boolean throwOnFailure = true;
    private Consumer<Task> onPoll;

    private WaitOptions() {
    }

    /** Every 2 s, for up to 10 minutes, throwing on a failed task. */
    public static WaitOptions defaults() {
        return new WaitOptions();
    }

    /** The gap between polls. 2 s is what the docs recommend. */
    public WaitOptions pollInterval(Duration interval) {
        this.pollInterval = interval;
        return this;
    }

    /** How long to keep polling before giving up. */
    public WaitOptions maxWait(Duration maxWait) {
        this.maxWait = maxWait;
        return this;
    }

    /** Return the failed task instead of throwing {@link TaskFailedException}. */
    public WaitOptions returnFailedTask() {
        this.throwOnFailure = false;
        return this;
    }

    /** Called with each non-final poll — a progress bar, a log line. */
    public WaitOptions onPoll(Consumer<Task> onPoll) {
        this.onPoll = onPoll;
        return this;
    }

    Duration pollInterval() {
        return pollInterval;
    }

    Duration maxWait() {
        return maxWait;
    }

    boolean throwOnFailure() {
        return throwOnFailure;
    }

    Consumer<Task> onPoll() {
        return onPoll;
    }
}
