package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import ec.edu.uce.hospitaldia.scheduling.application.ExpireUnpaidHold;
import ec.edu.uce.hospitaldia.scheduling.application.ExpiredPaymentHolds;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled job of BR-19 (DP-237): every minute it expires the paid bookings whose 30-minute hold ended
 * without a verified payment. Each appointment is expired in its own transaction, so one failure does
 * not stop the others; the next run tries it again. It is safe with several backend replicas, because
 * {@link ExpireUnpaidHold} locks each appointment and skips it when it is no longer PENDING.
 */
@Component
class UnpaidHoldExpirationJob {

    /** Appointments handled per run; any rest is handled in the next run. */
    static final int BATCH_SIZE = 100;

    private static final Logger LOGGER = LoggerFactory.getLogger(UnpaidHoldExpirationJob.class);

    private final ExpiredPaymentHolds expiredHolds;
    private final ExpireUnpaidHold expireUnpaidHold;
    private final Clock clock;

    UnpaidHoldExpirationJob(ExpiredPaymentHolds expiredHolds, ExpireUnpaidHold expireUnpaidHold, Clock clock) {
        this.expiredHolds = expiredHolds;
        this.expireUnpaidHold = expireUnpaidHold;
        this.clock = clock;
    }

    @Scheduled(cron = "${scheduling.booking.hold-expiration-cron}")
    void run() {
        for (UUID appointmentId : expiredHolds.appointmentsWithExpiredHold(clock.instant(), BATCH_SIZE)) {
            try {
                expireUnpaidHold.expire(appointmentId);
            } catch (RuntimeException failure) {
                LOGGER.warn("Could not expire the unpaid hold of appointment {}", appointmentId, failure);
            }
        }
    }
}
