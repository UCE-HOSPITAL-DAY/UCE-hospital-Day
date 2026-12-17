package ec.edu.uce.hospitaldia.scheduling.domain;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Objects;

/**
 * One block of a professional's weekly schedule in America/Guayaquil local time, for example
 * Monday 07:30 to 12:00, as stored in working_schedules.
 */
public record WorkingHours(DayOfWeek day, LocalTime start, LocalTime end) {

    public WorkingHours {
        Objects.requireNonNull(day, "day must not be null");
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(end, "end must not be null");
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("start must be before end");
        }
    }
}