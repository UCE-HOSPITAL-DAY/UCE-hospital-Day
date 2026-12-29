package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentRescheduled;
import ec.edu.uce.hospitaldia.scheduling.domain.AvailabilityCalculator;
import ec.edu.uce.hospitaldia.scheduling.domain.ModificationPolicy;
import ec.edu.uce.hospitaldia.scheduling.domain.PatientQuota;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Moves a confirmed appointment of the authenticated patient to a new time (DP-158, N15R).
 *
 * <p>Everything happens in one transaction, so a rejected new time leaves the original reservation
 * untouched. Locks are taken in this order: the appointment row, the patient (as in booking) and the
 * new day (shared, as in booking, so a closure of that day waits). Then the rules are checked on the
 * locked state with the backend clock, the professional and the new slot are checked again, the same
 * appointment is moved and the {@link AppointmentRescheduled} event is stored. No email and no payment
 * call happen here: the appointment keeps its billing and no new checkout is created.
 */
@Service
public class RescheduleAppointment {

    private final AppointmentRepository appointments;
    private final PatientQuotaLock patientQuotaLock;
    private final ClosedDayLock closedDayLock;
    private final ProfessionalAssignmentQuery professionalAssignments;
    private final ListAvailableSlots availableSlots;
    private final AppointmentEvents events;
    private final Clock clock;

    public RescheduleAppointment(
            AppointmentRepository appointments,
            PatientQuotaLock patientQuotaLock,
            ClosedDayLock closedDayLock,
            ProfessionalAssignmentQuery professionalAssignments,
            ListAvailableSlots availableSlots,
            AppointmentEvents events,
            Clock clock) {
        this.appointments = appointments;
        this.patientQuotaLock = patientQuotaLock;
        this.closedDayLock = closedDayLock;
        this.professionalAssignments = professionalAssignments;
        this.availableSlots = availableSlots;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Moves the appointment of the patient to {@code newStart}.
     *
     * @param patientId patient who asks, resolved from the authenticated user
     * @throws ResourceNotFoundException when the appointment does not exist
     * @throws ProfessionalNotInCareUnitException when the professional is no longer active in the unit
     * @throws SlotUnavailableException when the new slot is not free in the professional's schedule, the
     *     day is closed, or another reservation took it
     * @throws RuntimeException any rule of {@link ModificationPolicy#requirePatientCanReschedule}
     */
    @Transactional
    public void reschedule(UUID appointmentId, UUID patientId, Instant newStart) {
        Objects.requireNonNull(appointmentId, "appointmentId must not be null");
        Objects.requireNonNull(patientId, "patientId must not be null");
        Objects.requireNonNull(newStart, "newStart must not be null");

        LockedAppointment appointment = appointments.lockForChange(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment " + appointmentId + " not found"));
        LocalDate newDay = LocalDate.ofInstant(newStart, AvailabilityCalculator.INSTITUTION_ZONE);
        // The quota of the new day, without this appointment, so it is not counted twice.
        PatientQuota quota =
                patientQuotaLock.lockAndRead(patientId, appointment.careUnitId(), newDay, appointmentId);
        Instant now = clock.instant();
        TimeSlot newSlot = ModificationPolicy.requirePatientCanReschedule(
                patientId, appointment.patientId(), appointment.status(), appointment.start(), newStart, quota, now);

        closedDayLock.lockForBooking(newDay); // after the patient lock, before reading the closed days
        if (!professionalAssignments.isActiveIn(appointment.professionalId(), appointment.careUnitId())) {
            throw new ProfessionalNotInCareUnitException(appointment.professionalId(), appointment.careUnitId());
        }
        if (!availableSlots.forProfessional(appointment.professionalId()).contains(newSlot)) {
            throw new SlotUnavailableException("The slot at " + newSlot.start() + " is not available");
        }

        long revision = appointments.reschedule(appointmentId, newSlot);
        events.record(new AppointmentRescheduled(appointmentId, patientId, revision, now));
    }
}
