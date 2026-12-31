package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.application.AdminAppointmentPage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** One page of the administrator's appointment list, the most recent start first. */
public record AdminAppointmentPageResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AdminAppointmentResponse> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Zero-based page number") int page,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int size,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Matching appointments in every page")
                long totalItems) {

    static AdminAppointmentPageResponse of(AdminAppointmentPage page) {
        return new AdminAppointmentPageResponse(
                page.items().stream().map(AdminAppointmentResponse::of).toList(),
                page.page(),
                page.size(),
                page.totalItems());
    }
}
