package ec.edu.uce.hospitaldia.scheduling.domain;

/**
 * Lifecycle state of an {@link Appointment}.
 *
 * <p>A new appointment starts as {@link #PENDING} (payment required) or {@link #CONFIRMED} (free
 * student booking). PENDING and CONFIRMED are the active states that occupy a slot (BR-03).
 */
public enum AppointmentStatus {
    PENDING,
    CONFIRMED,
    ATTENDED,
    NO_SHOW,
    CANCELLED
}
