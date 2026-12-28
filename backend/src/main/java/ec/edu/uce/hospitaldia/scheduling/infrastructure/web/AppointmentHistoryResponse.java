package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.application.AppointmentHistoryPage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** One page of the patient's appointment history, the most recent first. */
public record AppointmentHistoryResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AppointmentResponse> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Zero-based page number") int page,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int size,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Appointments of the patient in every page")
                long totalItems) {

    static AppointmentHistoryResponse of(AppointmentHistoryPage page) {
        return new AppointmentHistoryResponse(
                page.items().stream().map(AppointmentResponse::of).toList(),
                page.page(),
                page.size(),
                page.totalItems());
    }
}
