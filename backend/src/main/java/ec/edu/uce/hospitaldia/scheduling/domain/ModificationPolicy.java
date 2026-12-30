package ec.edu.uce.hospitaldia.scheduling.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Domain service with the rules for changing an existing appointment ("ModificationPolicy" in
 * Confluence "Domain-Driven Design").
 *
 * <p>DP-151 adds the patient cancellation rule (BR-06, BR-16), DP-156 the rescheduling rule and DP-224
 * the administrative cancellation. The administrative rule is a different method that a patient never
 * reaches.
 */
public final class ModificationPolicy {

    /** A patient may cancel up to and including 30 minutes before the start (BR-06). */
    public static final Duration PATIENT_CANCELLATION_DEADLINE = Duration.ofMinutes(30);

    /** Longest note of an administrative cancellation, as stored with its event. */
    public static final int MAX_ADMIN_NOTE_LENGTH = 500;

    /** A patient may reschedule up to and including 30 minutes before the original start. */
    public static final Duration RESCHEDULE_DEADLINE = Duration.ofMinutes(30);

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

    /**
     * Checks that a patient may move a confirmed appointment to a new start and returns the new slot.
     * The appointment keeps its id, professional, care unit, status and billing mode; only its time
     * changes. The checks run in this order:
     *
     * <ol>
     *   <li>the patient owns the appointment (BR-16);
     *   <li>the appointment is CONFIRMED (a PENDING one must be paid first);
     *   <li>{@code now} is at most 30 minutes before the original start;
     *   <li>the new start is on the 15-minute grid;
     *   <li>the new start is from 1 to 24 hours after {@code now}, both included (BR-05);
     *   <li>the patient has room for the appointment at its new time (BR-04).
     * </ol>
     *
     * @param originalStart current start of the appointment
     * @param newStart requested start
     * @param quotaWithoutThisAppointment active appointments of the patient for the new time, read
     *     without this appointment, so it is not counted twice
     * @param now current time, from the backend clock
     * @return the new 15-minute slot
     * @throws AppointmentNotOwnedException when the requester is not the owner
     * @throws AppointmentNotConfirmedException when the appointment is not CONFIRMED
     * @throws RescheduleDeadlinePassedException when less than 30 minutes remain before the original start
     * @throws SlotOffGridException when the new start is not on the 15-minute grid
     * @throws ReplacementOutsideBookingWindowException when the new start is too soon or too late
     * @throws PatientQuotaExceededException when the new time would break a patient limit
     */
    public static TimeSlot requirePatientCanReschedule(
            UUID requesterId,
            UUID ownerId,
            AppointmentStatus status,
            Instant originalStart,
            Instant newStart,
            PatientQuota quotaWithoutThisAppointment,
            Instant now) {
        Objects.requireNonNull(requesterId, "requesterId");
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(originalStart, "originalStart");
        Objects.requireNonNull(newStart, "newStart");
        Objects.requireNonNull(quotaWithoutThisAppointment, "quotaWithoutThisAppointment");
        Objects.requireNonNull(now, "now");

        if (!requesterId.equals(ownerId)) {
            throw new AppointmentNotOwnedException("The appointment does not belong to this patient");
        }
        if (status != AppointmentStatus.CONFIRMED) {
            throw new AppointmentNotConfirmedException("A " + status + " appointment cannot be rescheduled");
        }
        if (now.isAfter(originalStart.minus(RESCHEDULE_DEADLINE))) {
            throw new RescheduleDeadlinePassedException(
                    "An appointment can be rescheduled only up to 30 minutes before it starts");
        }
        TimeSlot newSlot = TimeSlot.startingAt(newStart);
        if (!AvailabilityCalculator.isWithinBookingWindow(now, newStart)) {
            throw new ReplacementOutsideBookingWindowException(
                    "The new time must start between 1 and 24 hours from now");
        }
        quotaWithoutThisAppointment.requireRoomForOneMore();
        return newSlot;
    }

    /**
     * Checks that a professional may record the attendance result of an appointment now (BR-17). The
     * checks run in this order:
     *
     * <ol>
     *   <li>the requester is the professional assigned to the appointment;
     *   <li>the appointment is CONFIRMED, because ATTENDED and NO_SHOW are final;
     *   <li>ATTENDED is recorded from the start and NO_SHOW from the end of the appointment.
     * </ol>
     *
     * @param requesterId professional who asks, resolved from the authenticated user
     * @param assignedId professional assigned to the appointment
     * @param status current status of the appointment
     * @param slot start and end of the appointment
     * @param outcome result to record
     * @param now current time, from the backend clock
     * @throws AttendanceNotAllowedException when the requester is not the assigned professional
     * @throws AppointmentNotConfirmedException when the appointment is not CONFIRMED
     * @throws AttendanceTooEarlyException when it is still too early to record that result
     */
    public static void requireAssignedProfessionalCanRecordAttendance(
            UUID requesterId,
            UUID assignedId,
            AppointmentStatus status,
            TimeSlot slot,
            AttendanceOutcome outcome,
            Instant now) {
        Objects.requireNonNull(requesterId, "requesterId");
        Objects.requireNonNull(assignedId, "assignedId");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(slot, "slot");
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(now, "now");

        if (!requesterId.equals(assignedId)) {
            throw new AttendanceNotAllowedException("Only the assigned professional can record the attendance");
        }
        if (status != AppointmentStatus.CONFIRMED) {
            throw new AppointmentNotConfirmedException(
                    "Attendance can be recorded only for a CONFIRMED appointment, not " + status);
        }
        Instant allowedFrom = outcome == AttendanceOutcome.ATTENDED ? slot.start() : slot.end();
        if (now.isBefore(allowedFrom)) {
            throw new AttendanceTooEarlyException(outcome == AttendanceOutcome.ATTENDED
                    ? "ATTENDED can be recorded only from the start of the appointment"
                    : "NO_SHOW can be recorded only from the end of the appointment");
        }
    }

    /**
     * Checks that an administrator may cancel the appointment and returns the note to save (DP-224, N18).
     * Team decision: unlike the patient rule, there is no time limit while the appointment is still
     * active, so the hospital can cancel it even after its start, for example when the professional did
     * not come. This replaces "strictly before start" of BR-06 for the administrator.
     *
     * @param note why the hospital cancels it, in the administrator's own words; required
     * @return the note without surrounding blanks
     * @throws AppointmentNotActiveException when the appointment is ATTENDED, NO_SHOW or CANCELLED
     * @throws CancellationReasonRequiredException when the note is missing, blank or longer than 500
     */
    public static String requireAdminCanCancel(AppointmentStatus status, String note) {
        Objects.requireNonNull(status, "status");
        if (status != AppointmentStatus.PENDING && status != AppointmentStatus.CONFIRMED) {
            throw new AppointmentNotActiveException("A " + status + " appointment cannot be cancelled");
        }
        String stripped = note == null ? "" : note.strip();
        if (stripped.isEmpty() || stripped.codePointCount(0, stripped.length()) > MAX_ADMIN_NOTE_LENGTH) {
            throw new CancellationReasonRequiredException(
                    "An administrative cancellation needs a reason of 1 to " + MAX_ADMIN_NOTE_LENGTH + " characters");
        }
        return stripped;
    }
}
