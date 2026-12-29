package ec.edu.uce.hospitaldia.scheduling.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Output port: finds the appointments whose unpaid payment hold has ended (BR-19), owned by Payment. */
public interface ExpiredPaymentHolds {

    /** Appointments whose payment is still PENDING with a hold that ended at or before {@code now}. */
    List<UUID> appointmentsWithExpiredHold(Instant now, int limit);
}
