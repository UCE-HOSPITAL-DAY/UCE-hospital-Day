package ec.edu.uce.hospitaldia.scheduling.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * A period of time between two UTC instants, such as an appointment slot or an occupied reservation.
 *
 * <p>The end is exclusive, so a slot that ends at 08:00 and one that starts at 08:00 do not
 * overlap: adjacent appointments are allowed (BR-03).
 */
public record TimeSlot(Instant start, Instant end) {

    public TimeSlot {
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(end, "end must not be null");
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("start must be before end");
        }
    }

    /** Returns true when both periods share at least one instant. */
    public boolean overlaps(TimeSlot other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }
}