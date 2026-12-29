package ec.edu.uce.hospitaldia.payment.infrastructure.web;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Objects;
import java.util.UUID;

/**
 * Body of a checkout request. Any other field, such as an amount or a patient, is ignored. A missing
 * field makes the body unreadable, which is answered with 400.
 */
public record CreateCheckoutRequest(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID appointmentId) {

    public CreateCheckoutRequest {
        Objects.requireNonNull(appointmentId, "appointmentId is required");
    }
}
