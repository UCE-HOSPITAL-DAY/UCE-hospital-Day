package ec.edu.uce.hospitaldia.backend.integration;

import ec.edu.uce.hospitaldia.payment.application.PaidAppointments;
import ec.edu.uce.hospitaldia.scheduling.application.ConfirmPaidAppointment;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Connects the verified payments to the Scheduling confirmation (DP-236) without either bounded
 * context depending on the other, as HexagonalArchitectureTest requires.
 */
@Component
class PaidAppointmentBridge implements PaidAppointments {

    private final ConfirmPaidAppointment confirmPaidAppointment;

    PaidAppointmentBridge(ConfirmPaidAppointment confirmPaidAppointment) {
        this.confirmPaidAppointment = confirmPaidAppointment;
    }

    @Override
    public boolean lockPending(UUID appointmentId) {
        return confirmPaidAppointment.lockPending(appointmentId);
    }

    @Override
    public void confirm(UUID appointmentId) {
        confirmPaidAppointment.confirm(appointmentId);
    }
}
