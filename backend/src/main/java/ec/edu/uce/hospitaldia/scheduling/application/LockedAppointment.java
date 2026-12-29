package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * The current state of an appointment, read with its row locked until the transaction ends, so no
 * other change can happen between this check and the update.
 */
public record LockedAppointment(
        UUID patientId, UUID professionalId, UUID careUnitId, AppointmentStatus status, Instant start) {}
