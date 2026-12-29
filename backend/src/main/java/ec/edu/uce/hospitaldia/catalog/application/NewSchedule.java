package ec.edu.uce.hospitaldia.catalog.application;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** Data to create a block of a weekly schedule, in America/Guayaquil local time. The domain validates it. */
public record NewSchedule(DayOfWeek day, LocalTime start, LocalTime end) {}
