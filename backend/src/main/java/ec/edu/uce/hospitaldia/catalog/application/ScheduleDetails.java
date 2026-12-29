package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.WorkingSchedule;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;

/**
 * Administration view of a block of a weekly schedule, active or not. Unlike {@link WeeklyScheduleEntry},
 * it shows the id and the active flag, which the administrator needs to change the block.
 */
public record ScheduleDetails(
        UUID id, UUID professionalId, DayOfWeek day, LocalTime start, LocalTime end, boolean active) {

    static ScheduleDetails from(WorkingSchedule schedule) {
        return new ScheduleDetails(schedule.id(), schedule.professionalId(), schedule.day(), schedule.start(),
                schedule.end(), schedule.active());
    }
}
