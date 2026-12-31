package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import ec.edu.uce.hospitaldia.scheduling.application.AdminAppointmentView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/** One appointment in the administrator's list, with the contact of its patient. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AdminAppointmentResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) AppointmentResponse appointment,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID patientId,
        @Schema(description = "Patient first and last name; missing when the patient has no local profile")
                String patientName,
        @Schema(description = "Patient email; missing when the patient has no local profile") String patientEmail) {

    static AdminAppointmentResponse of(AdminAppointmentView view) {
        return new AdminAppointmentResponse(
                AppointmentResponse.of(view.appointment()),
                view.patientId(),
                view.patientContact() == null ? null : view.patientContact().fullName(),
                view.patientContact() == null ? null : view.patientContact().email());
    }
}
