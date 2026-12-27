package ec.edu.uce.hospitaldia.scheduling.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Calculates when the hold of a paid appointment booked now expires (BR-19), using the backend clock
 * and the duration set in {@code scheduling.booking.paid-hold}.
 */
@Component
public class PaidHoldExpiration {

    private final Clock clock;
    private final Duration hold;

    public PaidHoldExpiration(Clock clock, @Value("${scheduling.booking.paid-hold}") Duration hold) {
        if (!hold.isPositive()) {
            throw new IllegalArgumentException("scheduling.booking.paid-hold must be a positive duration");
        }
        this.clock = clock;
        this.hold = hold;
    }

    /** Returns the current time plus the configured hold. */
    public Instant expiresAt() {
        return clock.instant().plus(hold);
    }
}
