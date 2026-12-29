package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.NewSchedule;
import ec.edu.uce.hospitaldia.catalog.domain.InvalidCatalogDataException;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.DayOfWeek;
import java.time.LocalTime;

/** Body to add a block to a weekly schedule, in America/Guayaquil local time. The domain checks the hours. */
public record CreateScheduleRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "MONDAY", description = "Monday to Friday")
                DayOfWeek day,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", example = "07:30",
                description = "From 07:30, on the 15-minute grid")
                LocalTime start,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", example = "12:00",
                description = "Up to 16:00, on the 15-minute grid")
                LocalTime end) {

    NewSchedule toNewSchedule() {
        return new NewSchedule(required(day, "day"), required(start, "start"), required(end, "end"));
    }

    // A missing field is a malformed request (400), not a server error.
    private static <T> T required(T value, String field) {
        if (value == null) {
            throw new InvalidCatalogDataException(field + " is required");
        }
        return value;
    }
}
