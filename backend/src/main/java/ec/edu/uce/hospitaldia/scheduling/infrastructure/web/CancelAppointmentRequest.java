package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import io.swagger.v3.oas.annotations.media.Schema;

/** Optional body of a cancellation. Only an administrator sends it, and then the reason is required. */
public record CancelAppointmentRequest(
        @Schema(example = "La profesional no asistió por enfermedad",
                description = "Required for an ADMIN (1 to 500 characters); ignored for a PATIENT")
                String reason) {}
