package ec.edu.uce.hospitaldia.scheduling.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * A 15-minute appointment interval between two UTC instants, such as a free slot or an occupied
 * reservation.
 *
 * <p>Every slot lasts exactly {@link #DURATION} and starts on the common 15-minute grid in UTC
 * (minute 00, 15, 30 or 45, with no seconds). The end is exclusive, so a slot that ends at 08:00
 * and one that starts at 08:00 do not overlap: adjacent appointments are allowed (BR-03).
 */
public record TimeSlot(Instant start, Instant end) {

    /** Length of every appointment slot. */
    public static final Duration DURATION = Duration.ofMinutes(15);

    public TimeSlot {
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(end, "end must not be null");
        if (!Duration.between(start, end).equals(DURATION)) {
            throw new IllegalArgumentException("A time slot must last exactly 15 minutes");
        }
        if (start.getNano() != 0 || start.getEpochSecond() % DURATION.toSeconds() != 0) {
            throw new IllegalArgumentException("A time slot must start on the 15-minute grid in UTC");
        }
    }

    /** Returns the slot that starts at {@code start} and lasts {@link #DURATION}. */
    public static TimeSlot startingAt(Instant start) {
        Objects.requireNonNull(start, "start must not be null");
        return new TimeSlot(start, start.plus(DURATION));
    }

    public Duration duration() {
        return DURATION;
    }

    /** Returns true when both periods share at least one instant. */
    public boolean overlaps(TimeSlot other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }
}
