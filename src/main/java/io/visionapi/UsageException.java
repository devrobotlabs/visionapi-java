package io.visionapi;

/**
 * Bad arguments, caught before any HTTP call — and therefore before any credit moves.
 */
public class UsageException extends VisionException {

    private static final long serialVersionUID = 1L;

    public UsageException(String message) {
        super(message);
    }
}
