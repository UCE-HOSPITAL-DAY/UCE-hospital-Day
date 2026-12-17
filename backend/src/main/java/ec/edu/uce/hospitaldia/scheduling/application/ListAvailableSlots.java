package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.AvailabilityCalculator;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import ec.edu.uce.hospitaldia.scheduling.domain.WorkingHours;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lists the free 15-minute slots of a professional (DP-122).
 *
 * <p>Every input is read from its source of truth on each call: no cache decides availability. A
 * listed slot is not a hold; booking validates it again.
 */
@Service
public class ListAvailableSlots {

    /** Covers the 24-hour window plus the length of a slot that starts at its end. */
    private static final Duration LOOK_AHEAD = Duration.ofHours(25);

    private final ProfessionalScheduleReader schedules;
    private final ClosedDaysReader closedDays;
    private final OccupiedSlotsReader occupiedSlots;
    private final Clock clock;
    private final AvailabilityCalculator calculator = new AvailabilityCalculator();

    public ListAvailableSlots(
            ProfessionalScheduleReader schedules,
            ClosedDaysReader closedDays,
            OccupiedSlotsReader occupiedSlots,
            Clock clock) {
        this.schedules = schedules;
        this.closedDays = closedDays;
        this.occupiedSlots = occupiedSlots;
        this.clock = clock;
    }

    /**
     * Returns the free slots of the professional, ordered by start time.
     *
     * @throws ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException when the professional
     *     does not exist
     */
    @Transactional(readOnly = true)
    public List<TimeSlot> forProfessional(UUID professionalId) {
        Objects.requireNonNull(professionalId, "professionalId must not be null");
        List<WorkingHours> schedule = schedules.weeklyScheduleOf(professionalId);
        if (schedule.isEmpty()) {
            return List.of();
        }
        Instant now = clock.instant();
        LocalDate today = LocalDate.ofInstant(now, AvailabilityCalculator.INSTITUTION_ZONE);
        Set<LocalDate> closed = closedDays.closedDatesBetween(today, today.plusDays(1));
        List<TimeSlot> occupied = occupiedSlots.occupiedSlotsOf(professionalId, now, now.plus(LOOK_AHEAD));
        return calculator.calculateAvailableSlots(now, schedule, closed, occupied);
    }
}