package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.List;

/** Output port: reads the appointments of every patient for the administrator (DP-223). */
public interface AdminAppointmentsReader {

    /** Returns the matching appointments, the most recent start first. */
    List<StoredAppointment> find(AdminAppointmentFilter filter, int limit, long offset);

    /** Returns how many appointments match the filter. */
    long count(AdminAppointmentFilter filter);
}
