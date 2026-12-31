package ec.edu.uce.hospitaldia.catalog.application;

import java.time.LocalDate;

/**
 * Output port: locks a day before a closed day is added or removed, so the change and the bookings of
 * that day happen one after the other (BR-14, DP-136). Scheduling owns the lock; a bridge connects it.
 * Must run inside the transaction of the change.
 */
public interface ClosureLock {

    void lockDay(LocalDate date);
}
