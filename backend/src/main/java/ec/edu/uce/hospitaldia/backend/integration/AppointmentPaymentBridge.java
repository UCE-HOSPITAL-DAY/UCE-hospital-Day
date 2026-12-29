package ec.edu.uce.hospitaldia.backend.integration;

import ec.edu.uce.hospitaldia.payment.application.PayableAppointmentQuery;
import ec.edu.uce.hospitaldia.scheduling.application.AppointmentPaymentQueries;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Connects Payment to the public Scheduling queries (DP-232) without either bounded context
 * depending on the other, as HexagonalArchitectureTest requires.
 */
@Component
class AppointmentPaymentBridge implements PayableAppointmentQuery {

    private final AppointmentPaymentQueries appointmentPayments;

    AppointmentPaymentBridge(AppointmentPaymentQueries appointmentPayments) {
        this.appointmentPayments = appointmentPayments;
    }

    @Override
    public boolean isAwaitingPayment(UUID appointmentId, String patientSubject) {
        return appointmentPayments.isAwaitingPayment(appointmentId, patientSubject);
    }
}
