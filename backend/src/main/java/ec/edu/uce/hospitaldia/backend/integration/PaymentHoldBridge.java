package ec.edu.uce.hospitaldia.backend.integration;

import ec.edu.uce.hospitaldia.payment.application.PaidReservationHolds;
import ec.edu.uce.hospitaldia.scheduling.application.PaymentHoldOpener;
import ec.edu.uce.hospitaldia.scheduling.domain.PriceSnapshot;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Connects Scheduling to the public Payment holds (DP-141) without either bounded context depending
 * on the other, as HexagonalArchitectureTest requires. It only passes on the captured price.
 */
@Component
class PaymentHoldBridge implements PaymentHoldOpener {

    private final PaidReservationHolds paidReservationHolds;

    PaymentHoldBridge(PaidReservationHolds paidReservationHolds) {
        this.paidReservationHolds = paidReservationHolds;
    }

    @Override
    public void open(UUID appointmentId, PriceSnapshot price, Instant expiresAt) {
        paidReservationHolds.open(appointmentId, price.amountMinor(), price.currency(), expiresAt);
    }
}
