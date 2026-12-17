package ec.edu.uce.hospitaldia.catalog.application;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** Public view of one block of a professional's weekly schedule, in America/Guayaquil local time. */
public record WeeklyScheduleEntry(DayOfWeek day, LocalTime start, LocalTime end) {
}