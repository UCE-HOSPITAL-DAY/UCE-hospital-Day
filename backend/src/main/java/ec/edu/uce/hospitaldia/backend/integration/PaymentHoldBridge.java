package ec.edu.uce.hospitaldia.backend.integration;

import ec.edu.uce.hospitaldia.payment.application.PaidReservationHolds;
import ec.edu.uce.hospitaldia.scheduling.application.ExpiredPaymentHolds;
import ec.edu.uce.hospitaldia.scheduling.application.PaymentHoldCloser;
import ec.edu.uce.hospitaldia.scheduling.application.PaymentHoldOpener;
import ec.edu.uce.hospitaldia.scheduling.domain.PriceSnapshot;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Connects Scheduling to the public Payment holds (DP-141) without either bounded context depending
 * on the other, as HexagonalArchitectureTest requires. It only passes on the captured price, and
 * closes the unpaid hold of a cancelled appointment (DP-152) and lists the holds that ended (DP-237).
 */
@Component
class PaymentHoldBridge implements PaymentHoldOpener, PaymentHoldCloser, ExpiredPaymentHolds {

    private final PaidReservationHolds paidReservationHolds;

    PaymentHoldBridge(PaidReservationHolds paidReservationHolds) {
        this.paidReservationHolds = paidReservationHolds;
    }

    @Override
    public void open(UUID appointmentId, PriceSnapshot price, Instant expiresAt) {
        paidReservationHolds.open(appointmentId, price.amountMinor(), price.currency(), expiresAt);
    }

    @Override
    public void close(UUID appointmentId) {
        paidReservationHolds.expire(appointmentId);
    }

    @Override
    public List<UUID> appointmentsWithExpiredHold(Instant now, int limit) {
        return paidReservationHolds.appointmentsWithExpiredHold(now, limit);
    }
}
