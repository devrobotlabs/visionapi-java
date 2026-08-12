package io.visionapi;

/**
 * A delivery could not be trusted. Reject the request with a 400 and do not parse the body.
 */
public class WebhookSignatureException extends VisionException {

    private static final long serialVersionUID = 1L;

    public WebhookSignatureException(String message) {
        super(message);
    }
}
