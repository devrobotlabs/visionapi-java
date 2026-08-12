package io.visionapi;

/** Base class for everything this library throws. */
public class VisionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public VisionException(String message) {
        super(message);
    }

    public VisionException(String message, Throwable cause) {
        super(message, cause);
    }
}
