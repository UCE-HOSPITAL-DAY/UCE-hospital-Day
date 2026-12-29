package ec.edu.uce.hospitaldia.payment.infrastructure.web;

import ec.edu.uce.hospitaldia.payment.application.CheckoutSession;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Checkout created for the patient. */
public record CheckoutResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID paymentId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Stripe page where the patient pays")
                String checkoutUrl,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                description = "Time when the unpaid slot is released; a later payment does not confirm it")
                Instant holdExpiresAt) {

    static CheckoutResponse of(CheckoutSession session) {
        return new CheckoutResponse(session.paymentId(), session.checkoutUrl(), session.holdExpiresAt());
    }
}
