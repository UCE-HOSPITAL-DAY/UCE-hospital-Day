package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.PriceSnapshot;
import java.time.Instant;
import java.util.UUID;

/** Output port: opens the payment hold of a paid appointment, owned by the Payment context. */
public interface PaymentHoldOpener {

    /** Opens the hold in the current transaction, with the price captured at booking. */
    void open(UUID appointmentId, PriceSnapshot price, Instant expiresAt);
}
