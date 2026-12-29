package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import ec.edu.uce.hospitaldia.catalog.application.ProfessionalPage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** One page of the professionals, ordered by display name. */
public record AdminProfessionalPageResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AdminProfessionalResponse> items,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Zero-based page number") int page,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int size,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Professionals in every page")
                long totalItems) {

    static AdminProfessionalPageResponse of(ProfessionalPage page) {
        return new AdminProfessionalPageResponse(
                page.items().stream().map(AdminProfessionalResponse::of).toList(),
                page.page(),
                page.size(),
                page.totalItems());
    }
}
