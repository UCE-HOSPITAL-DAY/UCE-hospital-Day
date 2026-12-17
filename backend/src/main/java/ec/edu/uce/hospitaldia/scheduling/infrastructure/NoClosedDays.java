package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import ec.edu.uce.hospitaldia.scheduling.application.ClosedDaysReader;
import java.time.LocalDate;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Temporary adapter decided by the Product Owner in DP-122: there are no institutional closures
 * until closure administration exists (N18, DP-198), which will replace this class.
 */
@Component
class NoClosedDays implements ClosedDaysReader {

    @Override
    public Set<LocalDate> closedDatesBetween(LocalDate from, LocalDate to) {
        return Set.of();
    }
}