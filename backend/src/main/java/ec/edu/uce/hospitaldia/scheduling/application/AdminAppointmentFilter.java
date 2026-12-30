package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Optional filters of the administrator's appointment list (DP-223). A null value does not filter.
 *
 * @param date America/Guayaquil date of the appointment start
 */
public record AdminAppointmentFilter(
        UUID professionalId, UUID careUnitId, LocalDate date, AppointmentStatus status) {}
