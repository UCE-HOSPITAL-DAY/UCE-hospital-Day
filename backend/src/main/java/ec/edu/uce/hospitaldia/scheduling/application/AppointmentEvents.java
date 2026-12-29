package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentAttendanceRecorded;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentCancelled;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentConfirmed;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentRescheduled;

/**
 * Output port that stores appointment events in the current transaction (ADR-07). If the transaction
 * rolls back, the event is not stored either. Notifications and Audit read the stored events later,
 * so Scheduling never calls them or sends email directly.
 */
public interface AppointmentEvents {

    void record(AppointmentCancelled event);

    void record(AppointmentRescheduled event);

    void record(AppointmentAttendanceRecorded event);

    void record(AppointmentConfirmed event);
}
