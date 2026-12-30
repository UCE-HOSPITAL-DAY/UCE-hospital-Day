package ec.edu.uce.hospitaldia.catalog.application;

import java.time.LocalDate;

/** Thrown when the date is already a closed day. It is a conflict. */
public class ClosedDayAlreadyExistsException extends RuntimeException {

    public ClosedDayAlreadyExistsException(LocalDate date, Throwable cause) {
        super(date + " is already a closed day", cause);
    }
}
