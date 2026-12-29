package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentAttendanceRecorded;
import ec.edu.uce.hospitaldia.scheduling.domain.AttendanceNotAllowedException;
import ec.edu.uce.hospitaldia.scheduling.domain.AttendanceOutcome;
import ec.edu.uce.hospitaldia.scheduling.domain.ModificationPolicy;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records the attendance result of an appointment for its assigned professional (BR-17).
 *
 * <p>One transaction locks the appointment row, checks the attendance rule of {@link
 * ModificationPolicy} on the locked state with the backend clock, saves the new status and stores
 * the {@link AppointmentAttendanceRecorded} event. If any step fails, nothing is saved, so the change
 * is audited only when it really happened.
 */
@Service
public class RecordAttendance {

    private final AppointmentRepository appointments;
    private final PersonalAppointmentsReader reader;
    private final PatientIdentityQuery identities;
    private final ProfessionalUserQuery professionalUsers;
    private final AppointmentEvents events;
    private final Clock clock;

    public RecordAttendance(
            AppointmentRepository appointments,
            PersonalAppointmentsReader reader,
            PatientIdentityQuery identities,
            ProfessionalUserQuery professionalUsers,
            AppointmentEvents events,
            Clock clock) {
        this.appointments = appointments;
        this.reader = reader;
        this.identities = identities;
        this.professionalUsers = professionalUsers;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Records the result and returns the appointment with its new status.
     *
     * @param subject the {@code sub} claim of the validated token
     * @throws ResourceNotFoundException when the appointment does not exist
     * @throws AttendanceNotAllowedException when the user is not the assigned professional
     * @throws ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotConfirmedException when the
     *     appointment is not CONFIRMED
     * @throws ec.edu.uce.hospitaldia.scheduling.domain.AttendanceTooEarlyException when it is still too
     *     early to record that result
     */
    @Transactional
    public AppointmentSummary record(UUID appointmentId, String subject, AttendanceOutcome outcome) {
        Objects.requireNonNull(appointmentId, "appointmentId must not be null");
        Objects.requireNonNull(subject, "subject must not be null");
        Objects.requireNonNull(outcome, "outcome must not be null");

        LockedAppointment appointment = appointments.lockForChange(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment " + appointmentId + " not found"));
        // Identity uses the same user id for the professional's account and the catalog record.
        UUID userId = identities.patientIdOf(subject).orElseThrow(RecordAttendance::notAllowed);
        UUID professionalId = professionalUsers.professionalIdOf(userId).orElseThrow(RecordAttendance::notAllowed);
        Instant now = clock.instant();
        // Every appointment lasts one 15-minute slot, so its end follows from its start.
        TimeSlot slot = TimeSlot.startingAt(appointment.start());
        ModificationPolicy.requireAssignedProfessionalCanRecordAttendance(
                professionalId, appointment.professionalId(), appointment.status(), slot, outcome, now);

        appointments.markAttendance(appointmentId, outcome);
        events.record(new AppointmentAttendanceRecorded(appointmentId, userId, outcome, now));
        return reader.findById(appointmentId).orElseThrow().summary();
    }

    /** A user who is not linked to any professional gets the same answer as an unassigned one. */
    private static AttendanceNotAllowedException notAllowed() {
        return new AttendanceNotAllowedException("Only the assigned professional can record the attendance");
    }
}
