package ec.edu.uce.hospitaldia.scheduling.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain service with the rules for changing an existing appointment ("ModificationPolicy" in
 * Confluence "Domain-Driven Design").
 *
 * <p>DP-151 adds the patient cancellation rule (BR-06, BR-16). The administrative cancellation of
 * BR-06 for N18 (any active appointment strictly before start, with a mandatory reason) is a
 * different rule: it will get its own method here, and a patient must never reach it.
 */
public final class ModificationPolicy {

    /** A patient may cancel up to and including 30 minutes before the start (BR-06). */
    public static final Duration PATIENT_CANCELLATION_DEADLINE = Duration.ofMinutes(30);

    private ModificationPolicy() {}

    /**
     * Checks that a patient may cancel an appointment now. The checks run in this order, so a patient
     * learns nothing about an appointment of someone else:
     *
     * <ol>
     *   <li>the patient owns the appointment (BR-16);
     *   <li>the appointment is active, PENDING or CONFIRMED;
     *   <li>{@code now} is at most 30 minutes before the start (BR-06).
     * </ol>
     *
     * @param requesterId patient who asks to cancel
     * @param ownerId patient who booked the appointment
     * @param status current status of the appointment
     * @param start start of the appointment
     * @param now current time, from the backend clock
     * @throws AppointmentNotOwnedException when the requester is not the owner
     * @throws AppointmentNotActiveException when the appointment is ATTENDED, NO_SHOW or CANCELLED
     * @throws CancellationDeadlinePassedException when less than 30 minutes remain before the start
     */
    public static void requirePatientCanCancel(
            UUID requesterId, UUID ownerId, AppointmentStatus status, Instant start, Instant now) {
        Objects.requireNonNull(requesterId, "requesterId");
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(now, "now");

        if (!requesterId.equals(ownerId)) {
            throw new AppointmentNotOwnedException("The appointment does not belong to this patient");
        }
        if (status != AppointmentStatus.PENDING && status != AppointmentStatus.CONFIRMED) {
            throw new AppointmentNotActiveException("A " + status + " appointment cannot be cancelled");
        }
        if (now.isAfter(start.minus(PATIENT_CANCELLATION_DEADLINE))) {
            throw new CancellationDeadlinePassedException(
                    "An appointment can be cancelled only up to 30 minutes before it starts");
        }
    }
}
