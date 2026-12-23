package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import ec.edu.uce.hospitaldia.scheduling.domain.PriceSnapshot;
import java.util.Objects;
import java.util.Optional;

/**
 * Result of {@link BillingResolver}: how an appointment is billed.
 *
 * @param mode the billing mode
 * @param price the tariff to pay; present only for {@link BillingMode#SANDBOX_PAYMENT_REQUIRED}
 */
public record BillingDecision(BillingMode mode, Optional<PriceSnapshot> price) {

    public BillingDecision {
        Objects.requireNonNull(mode, "mode must not be null");
        Objects.requireNonNull(price, "price must not be null");
        if (price.isPresent() != (mode == BillingMode.SANDBOX_PAYMENT_REQUIRED)) {
            throw new IllegalArgumentException("Only a SANDBOX_PAYMENT_REQUIRED decision has a price, and it needs one");
        }
    }

    static BillingDecision freeStudent() {
        return new BillingDecision(BillingMode.FREE_STUDENT, Optional.empty());
    }

    static BillingDecision paymentRequired(PriceSnapshot tariff) {
        return new BillingDecision(BillingMode.SANDBOX_PAYMENT_REQUIRED, Optional.of(tariff));
    }
}
