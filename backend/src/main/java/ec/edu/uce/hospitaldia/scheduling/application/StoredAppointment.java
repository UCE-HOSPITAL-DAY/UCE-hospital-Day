package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.UUID;

/**
 * An appointment together with its owner. The owner is read only to decide who may see the
 * appointment; responses carry the summary alone.
 */
public record StoredAppointment(UUID patientId, AppointmentSummary summary) {}