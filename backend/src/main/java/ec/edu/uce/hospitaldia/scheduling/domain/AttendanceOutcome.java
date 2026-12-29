package ec.edu.uce.hospitaldia.scheduling.domain;

/**
 * Result that the assigned professional records for a confirmed appointment (BR-17). Both results
 * are final states of the appointment.
 */
public enum AttendanceOutcome {
    /** The patient came; allowed from the start of the appointment. */
    ATTENDED,
    /** The patient did not come; allowed from the end of the appointment. */
    NO_SHOW;

    /** The appointment status that this result sets. */
    public AppointmentStatus status() {
        return this == ATTENDED ? AppointmentStatus.ATTENDED : AppointmentStatus.NO_SHOW;
    }
}
