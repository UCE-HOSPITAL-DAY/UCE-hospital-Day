package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.ScheduleChanges;
import ec.edu.uce.hospitaldia.catalog.domain.InvalidCatalogDataException;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Optional;

/**
 * Body to change a block of a weekly schedule. Only the fields that are sent change; none of them accepts
 * JSON {@code null}.
 *
 * <p>It is a class with setters because a record cannot tell a missing field from JSON {@code null}:
 * Jackson calls a setter only for the fields in the body, so a missing one stays {@code null} here and
 * JSON {@code null} becomes an empty {@code Optional}.
 */
public class UpdateScheduleRequest {

    private Optional<DayOfWeek> day;
    private Optional<LocalTime> start;
    private Optional<LocalTime> end;
    private Optional<Boolean> active;

    @Schema(example = "MONDAY", description = "Monday to Friday")
    public void setDay(Optional<DayOfWeek> day) {
        this.day = day;
    }

    @Schema(type = "string", example = "07:30", description = "From 07:30, on the 15-minute grid")
    public void setStart(Optional<LocalTime> start) {
        this.start = start;
    }

    @Schema(type = "string", example = "12:00", description = "Up to 16:00, on the 15-minute grid")
    public void setEnd(Optional<LocalTime> end) {
        this.end = end;
    }

    @Schema(description = "false deactivates the block and true activates it again")
    public void setActive(Optional<Boolean> active) {
        this.active = active;
    }

    ScheduleChanges toChanges() {
        return new ScheduleChanges(
                sentValue(day, "day"),
                sentValue(start, "start"),
                sentValue(end, "end"),
                sentValue(active, "active"));
    }

    /** Returns the value, or {@code null} when the field was not sent. */
    private static <T> T sentValue(Optional<T> value, String field) {
        if (value == null) {
            return null;
        }
        return value.orElseThrow(() -> new InvalidCatalogDataException(field + " must not be null"));
    }
}
