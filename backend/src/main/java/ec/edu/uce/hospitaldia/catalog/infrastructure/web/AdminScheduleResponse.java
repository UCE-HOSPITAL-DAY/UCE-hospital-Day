package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonFormat;
import ec.edu.uce.hospitaldia.catalog.application.ScheduleDetails;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;

/** Block of a weekly schedule as the administrator sees it, in America/Guayaquil local time. */
public record AdminScheduleResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID professionalId,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "MONDAY") DayOfWeek day,
        // Same "HH:mm" form the requests accept, so the client sends back what it reads.
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", example = "07:30")
                @JsonFormat(pattern = "HH:mm")
                LocalTime start,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, type = "string", example = "12:00")
                @JsonFormat(pattern = "HH:mm")
                LocalTime end,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean active) {

    static AdminScheduleResponse of(ScheduleDetails schedule) {
        return new AdminScheduleResponse(schedule.id(), schedule.professionalId(), schedule.day(), schedule.start(),
                schedule.end(), schedule.active());
    }
}
