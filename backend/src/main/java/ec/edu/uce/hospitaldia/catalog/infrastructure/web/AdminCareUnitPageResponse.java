package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.CareUnitPage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** One page of the care units, ordered by name. */
public record AdminCareUnitPageResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AdminCareUnitResponse> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Zero-based page number") int page,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int size,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Care units in every page")
                long totalItems) {

    static AdminCareUnitPageResponse of(CareUnitPage page) {
        return new AdminCareUnitPageResponse(
                page.items().stream().map(AdminCareUnitResponse::of).toList(),
                page.page(),
                page.size(),
                page.totalItems());
    }
}
