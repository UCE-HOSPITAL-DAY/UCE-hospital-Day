package ec.edu.uce.hospitaldia.payment.application;

import java.util.UUID;

/** Output port: confirmation of a paid appointment, owned by the Scheduling context. */
public interface PaidAppointments {

    /**
     * Locks the appointment until the current transaction ends, so that it cannot expire or be
     * cancelled meanwhile.
     *
     * @return true when the appointment is PENDING
     */
    boolean lockPending(UUID appointmentId);

    /** Confirms the appointment locked by {@link #lockPending} in the same transaction. */
    void confirm(UUID appointmentId);
}
