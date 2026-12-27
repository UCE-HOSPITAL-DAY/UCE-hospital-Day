package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.Appointment;

/** Output port: persistence of appointments. */
public interface AppointmentRepository {

    /**
     * Inserts a new appointment.
     *
     * @throws SlotUnavailableException when the professional or the patient already has an active
     *     appointment at that time
     */
    void save(Appointment appointment);
}
