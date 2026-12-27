package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.Appointment;

/** Output port: persistence of appointments. */
public interface AppointmentRepository {

    /** Inserts a new appointment. */
    void save(Appointment appointment);
}
