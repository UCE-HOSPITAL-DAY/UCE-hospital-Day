package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.domain.AttendanceOutcome;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Objects;

/**
 * Body of an attendance request. Only ATTENDED and NO_SHOW are accepted; any other field, such as a
 * time or a professional, is ignored. A missing or unknown status makes the body unreadable, which is
 * answered with 400.
 */
public record RecordAttendanceRequest(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "ATTENDED") AttendanceOutcome status) {

    public RecordAttendanceRequest {
        Objects.requireNonNull(status, "status is required");
    }
}
