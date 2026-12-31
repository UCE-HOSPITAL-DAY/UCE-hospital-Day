package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.UUID;

/**
 * One appointment in the administrator's list, with its patient's contact.
 *
 * @param patientContact null when the patient has no local profile
 */
public record AdminAppointmentView(AppointmentSummary appointment, UUID patientId, PatientContact patientContact) {}
