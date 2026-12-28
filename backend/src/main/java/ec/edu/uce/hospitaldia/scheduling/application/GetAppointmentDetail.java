package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Returns one appointment to its patient, its assigned professional or an administrator. Anyone
 * else gets the same answer as for an appointment that does not exist, so nothing is disclosed.
 */
@Service
public class GetAppointmentDetail {

    private final PersonalAppointmentsReader appointments;
    private final PatientIdentityQuery identities;
    private final ProfessionalUserQuery professionalUsers;

    public GetAppointmentDetail(
            PersonalAppointmentsReader appointments,
            PatientIdentityQuery identities,
            ProfessionalUserQuery professionalUsers) {
        this.appointments = appointments;
        this.identities = identities;
        this.professionalUsers = professionalUsers;
    }

    /**
     * Returns the appointment summary when the viewer may see it.
     *
     * @throws ResourceNotFoundException when the appointment does not exist or the viewer may not
     *     see it
     */
    public AppointmentSummary detailOf(UUID appointmentId, AppointmentViewer viewer) {
        Objects.requireNonNull(appointmentId, "appointmentId must not be null");
        Objects.requireNonNull(viewer, "viewer must not be null");
        return appointments.findById(appointmentId)
                .filter(appointment -> mayView(viewer, appointment))
                .map(StoredAppointment::summary)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment " + appointmentId + " not found"));
    }

    private boolean mayView(AppointmentViewer viewer, StoredAppointment appointment) {
        if (viewer.admin()) {
            return true;
        }
        // Identity uses the same user id for the patient and for the professional's account.
        return identities.patientIdOf(viewer.subject())
                .filter(userId -> userId.equals(appointment.patientId())
                        || isAssignedProfessional(userId, appointment))
                .isPresent();
    }

    private boolean isAssignedProfessional(UUID userId, StoredAppointment appointment) {
        return professionalUsers.userIdOf(appointment.summary().professionalId())
                .filter(userId::equals)
                .isPresent();
    }
}