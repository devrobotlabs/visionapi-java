package io.visionapi;

/**
 * The request never produced a response: DNS, TLS, a reset connection, or a deadline that
 * elapsed locally.
 */
public class ConnectionException extends VisionException {

    private static final long serialVersionUID = 1L;

    public ConnectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
