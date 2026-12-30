package ec.edu.uce.hospitaldia.catalog.domain;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Objects;
import java.util.UUID;

/**
 * An institutional closed day, such as a national holiday, as an America/Guayaquil local date (BR-14).
 * No appointment can be booked or rescheduled into it.
 *
 * <p>Team rules for DP-222: only Monday to Friday can be closed, because weekends are always closed
 * (BR-01); a day is registered from 12 months ahead until 36 hours before it opens at 07:30, so no
 * patient can have booked it yet (bookings open 24 hours before each slot, BR-05); and it can be
 * removed only before the day starts, so past closures stay as a record.
 */
public record ClosedDay(UUID id, LocalDate date, String description) {

    public static final Duration REGISTRATION_DEADLINE = Duration.ofHours(36);
    public static final int MAX_MONTHS_AHEAD = 12;

    private static final ZoneId INSTITUTION_ZONE = ZoneId.of("America/Guayaquil");
    private static final LocalTime OPENING = LocalTime.of(7, 30);
    private static final int MAX_DESCRIPTION_LENGTH = 500;

    public ClosedDay {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(date, "date must not be null");
        description = RequiredText.atMost(
                MAX_DESCRIPTION_LENGTH, Objects.requireNonNullElse(description, "").strip(), "description");
    }

    /**
     * Creates a closed day after checking the team rules against {@code now}, from the backend clock.
     *
     * @throws ClosedDayNotAllowedException when the date is a weekend, too close or too far ahead
     */
    public static ClosedDay register(UUID id, LocalDate date, String description, Instant now) {
        Objects.requireNonNull(date, "date must not be null");
        Objects.requireNonNull(now, "now must not be null");
        if (date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY) {
            throw new ClosedDayNotAllowedException("Saturdays and Sundays are always closed");
        }
        Instant opening = date.atTime(OPENING).atZone(INSTITUTION_ZONE).toInstant();
        if (now.isAfter(opening.minus(REGISTRATION_DEADLINE))) {
            throw new ClosedDayNotAllowedException(
                    "A closed day must be registered at least 36 hours before it opens at 07:30");
        }
        if (date.isAfter(today(now).plusMonths(MAX_MONTHS_AHEAD))) {
            throw new ClosedDayNotAllowedException("A closed day can be registered at most 12 months ahead");
        }
        return new ClosedDay(id, date, description);
    }

    /**
     * Checks that this closed day can still be removed at {@code now}: only before the day starts.
     *
     * @throws ClosedDayNotAllowedException when the day has already started or passed
     */
    public void requireRemovable(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        if (!date.isAfter(today(now))) {
            throw new ClosedDayNotAllowedException("A closed day that has started or passed stays as a record");
        }
    }

    private static LocalDate today(Instant now) {
        return LocalDate.ofInstant(now, INSTITUTION_ZONE);
    }
}
