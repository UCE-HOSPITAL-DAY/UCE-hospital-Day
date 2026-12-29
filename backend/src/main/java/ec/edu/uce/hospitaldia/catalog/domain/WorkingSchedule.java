package ec.edu.uce.hospitaldia.catalog.domain;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Objects;
import java.util.UUID;

/**
 * One block of a professional's weekly schedule, in America/Guayaquil local time.
 *
 * <p>A block stays within the institutional hours (BR-01, BR-13): Monday to Friday, from 07:30 to 16:00,
 * on the 15-minute grid of the appointments. It is never deleted: {@link #deactivate()} keeps it while
 * no slot is offered from it.
 */
public record WorkingSchedule(
        UUID id, UUID professionalId, DayOfWeek day, LocalTime start, LocalTime end, boolean active) {

    private static final LocalTime OPENING = LocalTime.of(7, 30);
    private static final LocalTime CLOSING = LocalTime.of(16, 0);
    private static final int SLOT_MINUTES = 15;

    public WorkingSchedule {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(professionalId, "professionalId must not be null");
        Objects.requireNonNull(day, "day must not be null");
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(end, "end must not be null");
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            throw new ScheduleOutsideInstitutionalHoursException("day must be from Monday to Friday");
        }
        if (start.isBefore(OPENING) || end.isAfter(CLOSING)) {
            throw new ScheduleOutsideInstitutionalHoursException("the block must be between 07:30 and 16:00");
        }
        if (!start.isBefore(end)) {
            throw new ScheduleOutsideInstitutionalHoursException("start must be before end");
        }
        if (!onSlotGrid(start) || !onSlotGrid(end)) {
            throw new ScheduleOutsideInstitutionalHoursException("start and end must be on the 15-minute grid");
        }
    }

    public WorkingSchedule deactivate() {
        return new WorkingSchedule(id, professionalId, day, start, end, false);
    }

    private static boolean onSlotGrid(LocalTime time) {
        return time.getMinute() % SLOT_MINUTES == 0 && time.getSecond() == 0 && time.getNano() == 0;
    }
}
