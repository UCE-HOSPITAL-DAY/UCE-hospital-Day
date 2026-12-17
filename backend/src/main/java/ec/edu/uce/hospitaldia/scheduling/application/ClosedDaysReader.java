package ec.edu.uce.hospitaldia.scheduling.application;

import java.time.LocalDate;
import java.util.Set;

/** Output port: institutional closed days (BR-14). Closure administration arrives with N18. */
public interface ClosedDaysReader {

    /** Returns the closed America/Guayaquil dates between {@code from} and {@code to}, both included. */
    Set<LocalDate> closedDatesBetween(LocalDate from, LocalDate to);
}