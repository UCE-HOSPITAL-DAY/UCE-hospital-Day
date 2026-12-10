package ec.edu.uce.hospitaldia.shared.webhook;

/** Outcome of receiving a webhook request. */
public enum WebhookReceiptResult {
    /** The signature was missing or wrong; nothing was recorded or handled. */
    INVALID_SIGNATURE,
    /** The event id was already recorded; the handler was not called again. */
    DUPLICATE,
    /** The event was new: it was recorded and handled. */
    ACCEPTED
}
