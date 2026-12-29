package ec.edu.uce.hospitaldia.catalog.application;

import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * Partial change of a block of a weekly schedule. A {@code null} value keeps the current one.
 *
 * <p>The professional is not editable: a block that moves to another professional is a new block.
 *
 * @param active {@code true} to activate the block, {@code false} to deactivate it
 */
public record ScheduleChanges(DayOfWeek day, LocalTime start, LocalTime end, Boolean active) {}
