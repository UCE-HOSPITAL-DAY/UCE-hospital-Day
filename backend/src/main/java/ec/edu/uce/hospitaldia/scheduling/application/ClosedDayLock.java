package ec.edu.uce.hospitaldia.scheduling.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Output port that serializes closed-day changes with bookings (BR-14).
 *
 * <p>Both sides lock the same America/Guayaquil day inside their own transaction, and the lock is
 * released when that transaction commits or rolls back:
 *
 * <ul>
 *   <li>A booking locks the day in shared mode, so bookings of the same day do not wait for each
 *       other, and only then reads the closed days.
 *   <li>A closure change locks the day in exclusive mode, so it waits for the bookings in progress,
 *       and only then lists the affected appointments.
 * </ul>
 *
 * <p>So a closure committed first is seen by the booking, which is rejected, and a booking committed
 * first appears in the affected list. Lock order in a booking: first the patient lock
 * ({@link PatientQuotaLock}), then this day lock. A closure change takes only the day lock.
 */
public interface ClosedDayLock {

    /** Locks the day for a booking. Must run inside the booking transaction. */
    void lockForBooking(LocalDate localDay);

    /**
     * Locks the day for a closure change and returns the ids of its PENDING and CONFIRMED
     * appointments, ordered by start time; their status is not changed. Must run inside the closure
     * transaction. This is the hook for closure administration (DP-222).
     */
    List<UUID> lockForClosure(LocalDate closedDate);
}
