package ec.edu.uce.hospitaldia.backend.integration;

import ec.edu.uce.hospitaldia.catalog.application.ClosureLock;
import ec.edu.uce.hospitaldia.scheduling.application.ClosedDayLock;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

/**
 * Gives Catalog the exclusive day lock of Scheduling (DP-136) when a closed day is added or removed
 * (DP-222), without either bounded context depending on the other.
 */
@Component
class SchedulingClosureLockBridge implements ClosureLock {

    private final ClosedDayLock closedDayLock;

    SchedulingClosureLockBridge(ClosedDayLock closedDayLock) {
        this.closedDayLock = closedDayLock;
    }

    @Override
    public void lockDay(LocalDate date) {
        // The active appointments of the day are listed by DP-223; here only the lock matters.
        closedDayLock.lockForClosure(date);
    }
}
