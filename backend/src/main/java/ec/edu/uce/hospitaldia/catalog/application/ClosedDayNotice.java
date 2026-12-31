package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.ClosedDay;
import java.time.LocalDate;

/** What a patient sees of a closed day: only its date and description (DP-355). */
public record ClosedDayNotice(LocalDate date, String description) {

    static ClosedDayNotice from(ClosedDay closedDay) {
        return new ClosedDayNotice(closedDay.date(), closedDay.description());
    }
}
